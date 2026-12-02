package com.ministry.api.modules.orders.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderItemRequest(
        @NotNull @Positive Long bookId,
        @NotNull @Positive Integer quantity
) {}
