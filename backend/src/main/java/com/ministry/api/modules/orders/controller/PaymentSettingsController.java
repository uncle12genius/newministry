package com.ministry.api.modules.orders.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.orders.dto.PaymentSettingsRequest;
import com.ministry.api.modules.orders.dto.PaymentSettingsResponse;
import com.ministry.api.modules.orders.service.PaymentInstructionService;
import com.ministry.api.security.service.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/admin/payment-settings")
public class PaymentSettingsController {

    private final PaymentInstructionService paymentInstructionService;

    public PaymentSettingsController(PaymentInstructionService paymentInstructionService) {
        this.paymentInstructionService = paymentInstructionService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PAYMENT_VERIFY')")
    public ResponseEntity<ApiResponse<List<PaymentSettingsResponse>>> get() {
        return ResponseEntity.ok(ApiResponse.ok(
                paymentInstructionService.adminSettings(), "Payment settings retrieved"
        ));
    }

    @PutMapping
    @PreAuthorize("hasAuthority('PAYMENT_VERIFY')")
    public ResponseEntity<ApiResponse<List<PaymentSettingsResponse>>> update(
            @Valid @RequestBody PaymentSettingsRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                paymentInstructionService.update(request, actor, servletRequest.getRemoteAddr()),
                "Payment settings updated"
        ));
    }
}
