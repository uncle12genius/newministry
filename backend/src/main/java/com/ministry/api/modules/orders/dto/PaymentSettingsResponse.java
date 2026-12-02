package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.orders.entity.PaymentMethod;

import java.time.Instant;

public record PaymentSettingsResponse(
        PaymentMethod method,
        String displayName,
        String publicInstructions,
        String accountName,
        boolean enabled,
        String updatedBy,
        Instant updatedAt
) {}
