package com.ministry.api.modules.notifications;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;
import java.util.UUID;

public record EmailMessage(
        @NotBlank @Email String to,
        @NotBlank String subject,
        @NotBlank String templateName,
        Map<String, Object> variables,
        NotificationType notificationType,
        Long relatedOrderId,
        Long relatedInvitationId,
        String idempotencyKey
) {
    public EmailMessage(String to, String subject, String templateName, Map<String, Object> variables) {
        this(to, subject, templateName, variables, null, null, null, UUID.randomUUID().toString());
    }

    public NotificationType effectiveNotificationType() {
        if (notificationType != null) {
            return notificationType;
        }
        return switch (templateName) {
            case "email/user-invitation" -> NotificationType.ADMIN_INVITATION;
            case "email/account-activated" -> NotificationType.ACCOUNT_ACTIVATION;
            case "email/password-reset" -> NotificationType.PASSWORD_RESET;
            case "email/order-confirmation" -> NotificationType.ORDER_CONFIRMATION;
            case "email/payment-verified" -> NotificationType.PAYMENT_VERIFICATION;
            case "email/ebook-delivery" -> NotificationType.EBOOK_DELIVERY;
            case "email/order-cancelled" -> NotificationType.ORDER_CANCELLATION;
            default -> NotificationType.GENERAL;
        };
    }
}
