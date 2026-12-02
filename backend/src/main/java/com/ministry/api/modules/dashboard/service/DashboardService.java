package com.ministry.api.modules.dashboard.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.dashboard.dto.BookCategoryDistributionResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyOrderStatisticResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyRevenueResponse;
import com.ministry.api.modules.dashboard.dto.OrderStatusDistributionResponse;
import com.ministry.api.modules.dashboard.dto.RecentOrderResponse;
import com.ministry.api.modules.dashboard.dto.DashboardStatisticsResponse;
import com.ministry.api.modules.dashboard.dto.RecentActivityResponse;
import com.ministry.api.security.service.AuthenticatedUser;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public interface DashboardService {

    DashboardStatisticsResponse getStatistics(AuthenticatedUser user);

    List<BookCategoryDistributionResponse> getBookDistributionByCategory();

    List<MonthlyOrderStatisticResponse> getMonthlyOrders(LocalDate from, LocalDate to);

    List<MonthlyRevenueResponse> getMonthlyVerifiedRevenue(LocalDate from, LocalDate to);

    List<OrderStatusDistributionResponse> getOrderStatusDistribution();

    List<RecentOrderResponse> getRecentOrders(int limit);

    PageResponse<RecentActivityResponse> getRecentActivities(
            Instant fromDate, Instant toDate, int page, int size
    );

}
