package com.ministry.api.modules.orders.event;

public record OrderCancelledEvent(Long orderId, String reason) {}
