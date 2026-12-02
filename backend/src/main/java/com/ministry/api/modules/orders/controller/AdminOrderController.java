package com.ministry.api.modules.orders.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.orders.dto.OrderResponse;
import com.ministry.api.modules.orders.dto.RejectPaymentRequest;
import com.ministry.api.modules.orders.dto.UpdateOrderStatusRequest;
import com.ministry.api.modules.orders.dto.VerifyPaymentRequest;
import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentStatus;
import com.ministry.api.modules.orders.service.OrderService;
import com.ministry.api.security.service.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${app.api.base-path}/admin/orders")
@Tag(name = "Order Administration", description = "Permission-protected customer order management")
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ORDER_VIEW')")
    @Operation(summary = "Search and filter customer orders")
    public ResponseEntity<ApiResponse<PageResponse<OrderResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) PaymentStatus paymentStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.listOrders(search, status, paymentStatus, page, size), "Orders retrieved"
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ORDER_VIEW')")
    public ResponseEntity<ApiResponse<OrderResponse>> get(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.getOrder(id, actor.getPermissions().contains("PAYMENT_VERIFY")),
                "Order retrieved"
        ));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('ORDER_UPDATE')")
    public ResponseEntity<ApiResponse<OrderResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateOrderStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.updateOrderStatus(id, request, actor, servletRequest.getRemoteAddr()),
                "Order status updated"
        ));
    }

    @PostMapping("/{id}/verify-payment")
    @PreAuthorize("hasAuthority('PAYMENT_VERIFY')")
    public ResponseEntity<ApiResponse<OrderResponse>> verifyPayment(
            @PathVariable Long id,
            @Valid @RequestBody VerifyPaymentRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.verifyPayment(id, request, actor, servletRequest.getRemoteAddr()),
                "Payment verified"
        ));
    }

    @PostMapping("/{id}/reject-payment")
    @PreAuthorize("hasAuthority('PAYMENT_VERIFY')")
    public ResponseEntity<ApiResponse<OrderResponse>> rejectPayment(
            @PathVariable Long id,
            @Valid @RequestBody RejectPaymentRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                orderService.rejectPayment(id, request, actor, servletRequest.getRemoteAddr()),
                "Payment rejected"
        ));
    }
}
