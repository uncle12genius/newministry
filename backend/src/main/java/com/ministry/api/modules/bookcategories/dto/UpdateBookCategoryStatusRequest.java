package com.ministry.api.modules.bookcategories.dto;

import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateBookCategoryStatusRequest(
        @NotNull(message = "Category status is required")
        BookCategoryStatus status
) {}
