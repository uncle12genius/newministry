package com.ministry.api.modules.dashboard.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.dashboard.dto.DashboardStatisticsResponse;
import com.ministry.api.modules.dashboard.dto.BookCategoryDistributionResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyOrderStatisticResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyRevenueResponse;
import com.ministry.api.modules.dashboard.dto.OrderStatusDistributionResponse;
import com.ministry.api.modules.dashboard.dto.RecentOrderResponse;
import com.ministry.api.modules.dashboard.dto.RecentActivityResponse;
import com.ministry.api.modules.dashboard.service.DashboardService;
import com.ministry.api.security.service.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;

@RestController
@RequestMapping("${app.api.base-path}/admin/dashboard")
@Tag(name = "Admin Dashboard", description = "Permission-filtered administration dashboard analytics")
public class AdminDashboardController {

    private final DashboardService dashboardService;

    public AdminDashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/statistics")
    @PreAuthorize("hasAuthority('DASHBOARD_VIEW')")
    @Operation(summary = "Dashboard summary statistics")
    public ResponseEntity<ApiResponse<DashboardStatisticsResponse>> statistics(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                dashboardService.getStatistics(user),
                "Dashboard statistics retrieved; unavailable metrics identify modules not yet implemented"
        ));
    }

    @GetMapping("/orders/monthly")
    @PreAuthorize("hasAuthority('ORDER_VIEW')")
    @Operation(summary = "Monthly order statistics")
    public ResponseEntity<ApiResponse<java.util.List<MonthlyOrderStatisticResponse>>> monthlyOrders(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                dashboardService.getMonthlyOrders(from, to), "Monthly order statistics retrieved"
        ));
    }

    @GetMapping("/revenue/monthly")
    @PreAuthorize("hasAuthority('PAYMENT_VERIFY')")
    @Operation(summary = "Monthly verified sales revenue")
    public ResponseEntity<ApiResponse<java.util.List<MonthlyRevenueResponse>>> monthlyRevenue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                dashboardService.getMonthlyVerifiedRevenue(from, to), "Monthly verified revenue retrieved"
        ));
    }

    @GetMapping("/books/by-category")
    @PreAuthorize("hasAuthority('BOOK_VIEW') and hasAuthority('BOOK_CATEGORY_VIEW')")
    @Operation(summary = "Book distribution by category")
    public ResponseEntity<ApiResponse<java.util.List<BookCategoryDistributionResponse>>> bookDistribution() {
        return ResponseEntity.ok(ApiResponse.ok(
                dashboardService.getBookDistributionByCategory(),
                "Book distribution by category retrieved"
        ));
    }

    @GetMapping("/orders/by-status")
    @PreAuthorize("hasAuthority('ORDER_VIEW')")
    @Operation(summary = "Order distribution by status")
    public ResponseEntity<ApiResponse<java.util.List<OrderStatusDistributionResponse>>> orderDistribution() {
        return ResponseEntity.ok(ApiResponse.ok(
                dashboardService.getOrderStatusDistribution(), "Order distribution by status retrieved"
        ));
    }

    @GetMapping("/orders/recent")
    @PreAuthorize("hasAuthority('ORDER_VIEW')")
    @Operation(summary = "Recent bookstore orders")
    public ResponseEntity<ApiResponse<java.util.List<RecentOrderResponse>>> recentOrders(
            @RequestParam(defaultValue = "10") int limit
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                dashboardService.getRecentOrders(limit), "Recent orders retrieved"
        ));
    }

    @GetMapping("/activities/recent")
    @PreAuthorize("hasAuthority('USER_VIEW')")
    @Operation(summary = "Recent administrative activities")
    public ResponseEntity<ApiResponse<PageResponse<RecentActivityResponse>>> recentActivities(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                dashboardService.getRecentActivities(fromDate, toDate, page, size),
                "Recent administrative activities retrieved"
        ));
    }
}
