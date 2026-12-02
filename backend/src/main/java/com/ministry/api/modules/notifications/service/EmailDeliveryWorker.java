package com.ministry.api.modules.notifications.service;

import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.notifications.EmailAttachment;
import com.ministry.api.modules.notifications.EmailDeliveryStatus;
import com.ministry.api.modules.notifications.EmailMessage;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.notifications.SmtpEmailService;
import com.ministry.api.modules.notifications.entity.EmailDeliveryLog;
import com.ministry.api.modules.notifications.repository.EmailDeliveryLogRepository;
import com.ministry.api.modules.orders.delivery.dto.PreparedEbookDelivery;
import com.ministry.api.modules.orders.delivery.service.EbookDeliveryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class EmailDeliveryWorker {
    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryWorker.class);

    private final EmailDeliveryLogRepository repository;
    private final EmailDeliveryStateService stateService;
    private final EmailPayloadCipher payloadCipher;
    private final SmtpEmailService smtpEmailService;
    private final EbookDeliveryService ebookDeliveryService;
    private final AppProperties.EmailDeliveryProperties properties;

    public EmailDeliveryWorker(
            EmailDeliveryLogRepository repository,
            EmailDeliveryStateService stateService,
            EmailPayloadCipher payloadCipher,
            SmtpEmailService smtpEmailService,
            EbookDeliveryService ebookDeliveryService,
            AppProperties appProperties
    ) {
        this.repository = repository;
        this.stateService = stateService;
        this.payloadCipher = payloadCipher;
        this.smtpEmailService = smtpEmailService;
        this.ebookDeliveryService = ebookDeliveryService;
        this.properties = appProperties.emailDelivery();
    }

    @Scheduled(fixedDelayString = "${EMAIL_DELIVERY_POLL_MILLISECONDS:5000}")
    public void processDueDeliveries() {
        Instant now = Instant.now();
        stateService.failExhaustedLeases(now.minusSeconds(300), now);
        List<Long> work = repository.findWork(
                now,
                properties.maxAutomaticAttempts(),
                EmailDeliveryStatus.PROCESSING,
                EmailDeliveryStatus.PENDING,
                EmailDeliveryStatus.FAILED,
                now.minusSeconds(300),
                PageRequest.of(0, properties.batchSize())
        );
        for (Long id : work) {
            process(id);
        }
    }

    private void process(Long id) {
        EmailDeliveryLog delivery = stateService.claim(id);
        if (delivery == null) {
            return;
        }
        try {
            if (delivery.getNotificationType() == NotificationType.ADMIN_INVITATION
                    && !stateService.invitationIsPending(delivery.getRelatedInvitationId())) {
                stateService.cancel(id);
                return;
            }
            EmailMessage message;
            List<EmailAttachment> attachments = List.of();
            if (delivery.getNotificationType() == NotificationType.EBOOK_DELIVERY) {
                EmailMessage queuedMessage = payloadCipher.decrypt(delivery);
                boolean freeOnly = Boolean.TRUE.equals(queuedMessage.variables().get("freeOnly"));
                if (!ebookDeliveryService.hasEligibleDigitalItems(delivery.getRelatedOrderId(), freeOnly)) {
                    stateService.cancelEbookDelivery(id);
                    return;
                }
                PreparedEbookDelivery prepared = ebookDeliveryService.prepare(
                        delivery.getRelatedOrderId(), delivery.getIdempotencyKey(), freeOnly
                );
                message = prepared.message();
                attachments = prepared.attachments();
            } else {
                message = payloadCipher.decrypt(delivery);
            }
            smtpEmailService.dispatchEmail(message, attachments);
            stateService.accepted(id);
        } catch (RuntimeException ex) {
            String errorCode = ex.getClass().getSimpleName().replaceAll("[^A-Za-z0-9_]", "");
            if (errorCode.length() > 80) {
                errorCode = errorCode.substring(0, 80);
            }
            stateService.failed(id, errorCode.isBlank() ? "DELIVERY_FAILED" : errorCode);
            log.warn("Email delivery failed for id={} errorType={}", id, ex.getClass().getSimpleName());
        }
    }
}
