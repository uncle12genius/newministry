package com.ministry.api.modules.books.dto;

import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.books.entity.BookStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record BookResponse(
        Long id,
        String name,
        String slug,
        String description,
        Long categoryId,
        String categoryName,
        String coverImageUrl,
        BookFormat format,
        BigDecimal price,
        Integer availableQuantity,
        boolean ebookAvailable,
        BookStatus status,
        String createdBy,
        Instant createdAt,
        Instant updatedAt
) {}
