package com.ministry.api.modules.notifications;

public enum EmailDeliveryStatus {
    PENDING,
    PROCESSING,
    SMTP_ACCEPTED,
    FAILED,
    CANCELLED
}
