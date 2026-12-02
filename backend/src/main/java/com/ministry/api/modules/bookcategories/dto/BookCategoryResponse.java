package com.ministry.api.modules.bookcategories.dto;

import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;

import java.time.Instant;

public record BookCategoryResponse(
        Long id,
        String name,
        String slug,
        BookCategoryStatus status,
        Long booksCount,
        boolean booksCountAvailable,
        String createdBy,
        Instant createdAt,
        Instant updatedAt
) {}
