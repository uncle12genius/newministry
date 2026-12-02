package com.ministry.api.modules.dashboard.dto;

import java.math.BigDecimal;

public record MonthlyRevenueResponse(
        String month,
        BigDecimal verifiedRevenue
) {}
