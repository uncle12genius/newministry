package com.ministry.api.modules.dashboard.dto;

import com.ministry.api.modules.orders.entity.OrderStatus;

public record OrderStatusDistributionResponse(OrderStatus status, long orderCount) {}
