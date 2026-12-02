package com.ministry.api.modules.devotions.dto;

import com.ministry.api.modules.devotions.entity.DevotionStatus;

import java.time.Instant;
import java.time.LocalDate;

public record DevotionResponse(
        Long id,
        String title,
        String slug,
        LocalDate devotionDate,
        String content,
        DevotionStatus status,
        Instant publishedAt,
        String createdBy,
        Instant createdAt,
        Instant updatedAt
) {}
