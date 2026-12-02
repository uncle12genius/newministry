package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderReceiptResponse(
        String orderReference,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        BigDecimal total,
        Instant reservationExpiresAt,
        Instant createdAt,
        List<OrderItemResponse> items
) {}
