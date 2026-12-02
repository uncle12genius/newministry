package com.ministry.api.modules.orders.event;

import java.math.BigDecimal;

public record PaymentVerifiedEvent(
        Long orderId,
        String orderReference,
        String customerEmail,
        String customerName,
        BigDecimal total
) {}
