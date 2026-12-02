package com.ministry.api.modules.notifications.service;

import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.invitations.repository.UserInvitationRepository;
import com.ministry.api.modules.invitations.InvitationStatus;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.notifications.EmailDeliveryStatus;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.notifications.entity.EmailDeliveryLog;
import com.ministry.api.modules.notifications.repository.EmailDeliveryLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class EmailDeliveryStateService {

    private final EmailDeliveryLogRepository deliveryRepository;
    private final UserInvitationRepository invitationRepository;
    private final AppProperties.EmailDeliveryProperties properties;

    public EmailDeliveryStateService(
            EmailDeliveryLogRepository deliveryRepository,
            UserInvitationRepository invitationRepository,
            AppProperties appProperties
    ) {
        this.deliveryRepository = deliveryRepository;
        this.invitationRepository = invitationRepository;
        this.properties = appProperties.emailDelivery();
    }

    @Transactional
    public EmailDeliveryLog claim(Long id) {
        Instant now = Instant.now();
        int updated = deliveryRepository.claim(
                id,
                now,
                now.minusSeconds(300),
                properties.maxAutomaticAttempts(),
                EmailDeliveryStatus.PROCESSING,
                EmailDeliveryStatus.PENDING,
                EmailDeliveryStatus.FAILED
        );
        if (updated == 0) {
            return null;
        }
        return deliveryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Email delivery record not found"));
    }

    @Transactional
    public void failExhaustedLeases(Instant staleBefore, Instant now) {
        deliveryRepository.failExhaustedLeases(
                EmailDeliveryStatus.PROCESSING,
                EmailDeliveryStatus.FAILED,
                now,
                staleBefore,
                properties.maxAutomaticAttempts()
        );
    }

    @Transactional
    public void accepted(Long id) {
        EmailDeliveryLog delivery = requireDelivery(id);
        Instant now = Instant.now();
        delivery.setDeliveryStatus(EmailDeliveryStatus.SMTP_ACCEPTED);
        delivery.setPayloadEncrypted(null);
        delivery.setSentAt(now);
        delivery.setUpdatedAt(now);
        delivery.setLastErrorCode(null);
        delivery.setLastErrorMessage(null);
        updateInvitationDelivery(delivery, true, null);
    }

    @Transactional
    public void failed(Long id, String errorCode) {
        EmailDeliveryLog delivery = requireDelivery(id);
        Instant now = Instant.now();
        delivery.setDeliveryStatus(EmailDeliveryStatus.FAILED);
        delivery.setUpdatedAt(now);
        delivery.setLastErrorCode(errorCode);
        delivery.setLastErrorMessage("Email could not be submitted; automatic retry may be scheduled.");
        long multiplier = 1L << Math.min(20, Math.max(0, delivery.getAttemptCount() - 1));
        long delay = properties.retryBaseSeconds() > properties.maxRetrySeconds() / multiplier
                ? properties.maxRetrySeconds()
                : Math.min(properties.maxRetrySeconds(), properties.retryBaseSeconds() * multiplier);
        delivery.setNextAttemptAt(now.plusSeconds(delay));
        updateInvitationDelivery(delivery, false, delivery.getLastErrorMessage());
    }

    @Transactional
    public EmailDeliveryLog retry(Long id) {
        EmailDeliveryLog delivery = deliveryRepository.findByIdAndDeliveryStatus(id, EmailDeliveryStatus.FAILED)
                .orElseThrow(() -> new ConflictException("Only failed email deliveries can be retried"));
        if (delivery.getNotificationType() == NotificationType.ADMIN_INVITATION
                && !invitationIsPending(delivery.getRelatedInvitationId())) {
            throw new ConflictException("The invitation is no longer active and its email cannot be retried");
        }
        Instant now = Instant.now();
        delivery.setDeliveryStatus(EmailDeliveryStatus.PENDING);
        delivery.setNextAttemptAt(now);
        delivery.setLastErrorCode(null);
        delivery.setLastErrorMessage(null);
        delivery.setUpdatedAt(now);
        return delivery;
    }

    @Transactional(readOnly = true)
    public boolean invitationIsPending(Long invitationId) {
        return invitationId != null && invitationRepository.findById(invitationId)
                .filter(invitation -> invitation.getStatus() == InvitationStatus.PENDING)
                .filter(invitation -> invitation.getExpiresAt().isAfter(Instant.now()))
                .filter(invitation -> invitation.getUser().getStatus() == AccountStatus.INVITED)
                .isPresent();
    }

    @Transactional
    public void cancel(Long id) {
        EmailDeliveryLog delivery = requireDelivery(id);
        delivery.setDeliveryStatus(EmailDeliveryStatus.CANCELLED);
        delivery.setPayloadEncrypted(null);
        delivery.setUpdatedAt(Instant.now());
        delivery.setLastErrorCode("INVITATION_INVALIDATED");
        delivery.setLastErrorMessage("Invitation is no longer active.");
    }

    @Transactional
    public void cancelEbookDelivery(Long id) {
        EmailDeliveryLog delivery = requireDelivery(id);
        delivery.setDeliveryStatus(EmailDeliveryStatus.CANCELLED);
        delivery.setPayloadEncrypted(null);
        delivery.setUpdatedAt(Instant.now());
        delivery.setLastErrorCode("EBOOK_ENTITLEMENT_INVALID");
        delivery.setLastErrorMessage("No eligible digital entitlement remains for this order.");
    }

    private EmailDeliveryLog requireDelivery(Long id) {
        return deliveryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Email delivery record not found"));
    }

    private void updateInvitationDelivery(EmailDeliveryLog delivery, boolean accepted, String error) {
        if (delivery.getRelatedInvitationId() == null
                || delivery.getNotificationType() != com.ministry.api.modules.notifications.NotificationType.ADMIN_INVITATION) {
            return;
        }
        invitationRepository.findById(delivery.getRelatedInvitationId()).ifPresent(invitation -> {
            invitation.setEmailDeliveryAttempts(delivery.getAttemptCount());
            invitation.setEmailDeliveryStatus(accepted
                    ? com.ministry.api.modules.invitations.EmailDeliveryStatus.SENT
                    : com.ministry.api.modules.invitations.EmailDeliveryStatus.FAILED);
            invitation.setEmailLastError(error);
            if (accepted) {
                invitation.setEmailSentAt(Instant.now());
            }
        });
    }
}
