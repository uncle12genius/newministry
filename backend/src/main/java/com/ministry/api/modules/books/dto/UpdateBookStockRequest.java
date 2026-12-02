package com.ministry.api.modules.books.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record UpdateBookStockRequest(
        @NotNull @PositiveOrZero Integer availableQuantity
) {}
