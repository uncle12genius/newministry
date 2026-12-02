package com.ministry.api.modules.orders.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.orders.dto.CreateOrderRequest;
import com.ministry.api.modules.orders.dto.OrderResponse;
import com.ministry.api.modules.orders.dto.OrderReceiptResponse;
import com.ministry.api.modules.orders.dto.RejectPaymentRequest;
import com.ministry.api.modules.orders.dto.UpdateOrderStatusRequest;
import com.ministry.api.modules.orders.dto.VerifyPaymentRequest;
import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentStatus;
import com.ministry.api.security.service.AuthenticatedUser;

public interface OrderService {

    OrderReceiptResponse checkout(CreateOrderRequest request, String idempotencyKey, String ipAddress);

    PageResponse<OrderResponse> listOrders(
            String search, OrderStatus orderStatus, PaymentStatus paymentStatus, int page, int size
    );

    OrderResponse getOrder(Long id, boolean includePaymentEvidence);

    OrderResponse updateOrderStatus(
            Long id, UpdateOrderStatusRequest request, AuthenticatedUser actor, String ipAddress
    );

    OrderResponse verifyPayment(
            Long id, VerifyPaymentRequest request, AuthenticatedUser actor, String ipAddress
    );

    OrderResponse rejectPayment(
            Long id, RejectPaymentRequest request, AuthenticatedUser actor, String ipAddress
    );

    void expireReservations();
}
