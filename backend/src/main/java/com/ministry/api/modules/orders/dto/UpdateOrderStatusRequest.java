package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.orders.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateOrderStatusRequest(
        @NotNull OrderStatus status,
        @Size(max = 500) String note
) {}
