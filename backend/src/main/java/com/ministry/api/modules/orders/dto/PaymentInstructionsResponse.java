package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.orders.entity.PaymentMethod;

public record PaymentInstructionsResponse(
        PaymentMethod method,
        String displayName,
        String publicInstructions,
        String accountName
) {}
