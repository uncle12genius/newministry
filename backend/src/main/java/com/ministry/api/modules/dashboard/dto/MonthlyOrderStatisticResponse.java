package com.ministry.api.modules.dashboard.dto;

public record MonthlyOrderStatisticResponse(
        String month,
        long totalOrders,
        long pendingOrders,
        long completedOrders
) {}
