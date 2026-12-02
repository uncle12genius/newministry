package com.ministry.api.modules.notifications.service;

import com.ministry.api.modules.notifications.EmailDeliveryStatus;
import com.ministry.api.modules.notifications.EmailMessage;
import com.ministry.api.modules.notifications.EmailService;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.notifications.repository.EmailDeliveryLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;

@Service
public class PersistentEmailService implements EmailService {

    private final EmailDeliveryLogRepository repository;
    private final EmailPayloadCipher payloadCipher;

    public PersistentEmailService(EmailDeliveryLogRepository repository, EmailPayloadCipher payloadCipher) {
        this.repository = repository;
        this.payloadCipher = payloadCipher;
    }

    @Override
    @Transactional
    public void sendTemplatedEmail(EmailMessage message) {
        if (!StringUtils.hasText(message.to())
                || !StringUtils.hasText(message.subject())
                || !StringUtils.hasText(message.templateName())
                || !StringUtils.hasText(message.idempotencyKey())
                || message.idempotencyKey().length() > 191
                || message.to().length() > 254) {
            throw new IllegalArgumentException("Email recipient, subject, template, and idempotency key are required");
        }

        Instant now = Instant.now();
        repository.enqueueIfAbsent(
                message.idempotencyKey(),
                message.effectiveNotificationType().name(),
                message.to(),
                message.relatedOrderId(),
                message.relatedInvitationId(),
                payloadCipher.encrypt(message),
                now
        );
    }

    @Override
    @Transactional
    public void cancelPendingInvitationEmails(Long invitationId) {
        repository.cancelInvitationDeliveries(
                invitationId,
                NotificationType.ADMIN_INVITATION,
                java.util.List.of(EmailDeliveryStatus.PENDING, EmailDeliveryStatus.FAILED),
                EmailDeliveryStatus.CANCELLED,
                Instant.now()
        );
    }
}
