package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentStatus;

import java.time.Instant;

public record OrderStatusHistoryResponse(
        OrderStatus fromStatus,
        OrderStatus toStatus,
        PaymentStatus paymentStatus,
        String changedBy,
        String note,
        Instant createdAt
) {}
