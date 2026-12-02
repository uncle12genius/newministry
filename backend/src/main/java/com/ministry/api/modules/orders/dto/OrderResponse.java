package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentMethod;
import com.ministry.api.modules.orders.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderReference,
        String customerFullName,
        String customerEmail,
        String customerPhone,
        String deliveryAddress,
        PaymentMethod paymentMethod,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        BigDecimal total,
        Instant reservationExpiresAt,
        Instant createdAt,
        List<OrderItemResponse> items,
        List<OrderStatusHistoryResponse> statusHistory,
        String submittedPaymentReference,
        String paymentConfirmationDetails,
        String verifiedTransactionReference
) {}
