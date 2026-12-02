package com.ministry.api.modules.dashboard.dto;

public record BookCategoryDistributionResponse(
        Long categoryId,
        String categoryName,
        long bookCount
) {}
