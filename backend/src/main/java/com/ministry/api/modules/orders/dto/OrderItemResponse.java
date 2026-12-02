package com.ministry.api.modules.orders.dto;

import com.ministry.api.modules.books.entity.BookFormat;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long bookId,
        String bookName,
        String bookSlug,
        BookFormat format,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal
) {}
