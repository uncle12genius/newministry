package com.ministry.api.modules.orders.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.orders.dto.CreateOrderRequest;
import com.ministry.api.modules.orders.dto.OrderReceiptResponse;
import com.ministry.api.modules.orders.dto.PaymentInstructionsResponse;
import com.ministry.api.modules.orders.service.OrderService;
import com.ministry.api.modules.orders.service.PaymentInstructionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}")
@Tag(name = "Checkout", description = "Public manual-payment checkout")
public class OrderCheckoutController {

    private final OrderService orderService;
    private final PaymentInstructionService paymentInstructionService;

    public OrderCheckoutController(
            OrderService orderService,
            PaymentInstructionService paymentInstructionService
    ) {
        this.orderService = orderService;
        this.paymentInstructionService = paymentInstructionService;
    }

    @GetMapping("/payment-instructions")
    @Operation(summary = "List enabled public payment instructions")
    public ResponseEntity<ApiResponse<List<PaymentInstructionsResponse>>> paymentInstructions() {
        return ResponseEntity.ok(ApiResponse.ok(
                paymentInstructionService.publicInstructions(), "Payment instructions retrieved"
        ));
    }

    @PostMapping("/orders")
    @Operation(summary = "Place an order and submit payment evidence")
    public ResponseEntity<ApiResponse<OrderReceiptResponse>> checkout(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            jakarta.servlet.http.HttpServletRequest servletRequest
    ) {
        OrderReceiptResponse response = orderService.checkout(
                request, idempotencyKey, servletRequest.getRemoteAddr()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(response, "Order created; payment awaits verification"));
    }
}
