package com.ministry.api.modules.notifications.dto;

import com.ministry.api.modules.notifications.EmailDeliveryStatus;
import com.ministry.api.modules.notifications.NotificationType;

import java.time.Instant;

public record EmailDeliveryResponse(
        Long id,
        NotificationType notificationType,
        String recipient,
        Long relatedOrderId,
        Long relatedInvitationId,
        EmailDeliveryStatus status,
        int attemptCount,
        Instant createdAt,
        Instant lastAttemptAt,
        Instant sentAt,
        Instant nextAttemptAt,
        String errorCode,
        String safeError
) {}
