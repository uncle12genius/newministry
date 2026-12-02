package com.ministry.api.modules.notifications.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.notifications.dto.EmailDeliveryResponse;
import com.ministry.api.modules.notifications.service.NotificationAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${app.api.base-path}/admin")
@Tag(name = "Email Notifications", description = "Protected email delivery status, retry, and eBook resend operations")
public class AdminNotificationController {

    private final NotificationAdminService notificationAdminService;

    public AdminNotificationController(NotificationAdminService notificationAdminService) {
        this.notificationAdminService = notificationAdminService;
    }

    @GetMapping("/orders/{orderId}/email-deliveries")
    @PreAuthorize("hasAuthority('ORDER_VIEW')")
    @Operation(summary = "View email delivery status for an order")
    public ResponseEntity<ApiResponse<PageResponse<EmailDeliveryResponse>>> orderDeliveries(
            @PathVariable Long orderId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                notificationAdminService.orderDeliveries(orderId, page, size),
                "Order email delivery records retrieved"
        ));
    }

    @GetMapping("/notifications")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "View administrative notification delivery history")
    public ResponseEntity<ApiResponse<PageResponse<EmailDeliveryResponse>>> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                notificationAdminService.notificationHistory(page, size),
                "Notification history retrieved"
        ));
    }

    @PostMapping("/notifications/{deliveryId}/retry")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Retry a failed email delivery")
    public ResponseEntity<ApiResponse<EmailDeliveryResponse>> retry(@PathVariable Long deliveryId) {
        return ResponseEntity.ok(ApiResponse.ok(
                notificationAdminService.retry(deliveryId),
                "Email delivery queued for retry"
        ));
    }

    @PostMapping("/orders/{orderId}/ebook-delivery")
    @PreAuthorize("hasAuthority('PAYMENT_VERIFY')")
    @Operation(summary = "Resend entitled eBooks for an order")
    public ResponseEntity<ApiResponse<Void>> resendEbooks(@PathVariable Long orderId) {
        notificationAdminService.resendEbooks(orderId);
        return ResponseEntity.accepted().body(ApiResponse.okMessage("Eligible eBook delivery queued"));
    }
}
