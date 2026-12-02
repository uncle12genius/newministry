package com.ministry.api.modules.dashboard.dto;

import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RecentOrderResponse(
        String orderReference,
        String customerName,
        String customerEmail,
        BigDecimal total,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        Instant createdAt
) {}
