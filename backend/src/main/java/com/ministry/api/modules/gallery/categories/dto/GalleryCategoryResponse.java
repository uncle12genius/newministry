package com.ministry.api.modules.gallery.categories.dto;

import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;

import java.time.Instant;

public record GalleryCategoryResponse(
        Long id,
        String name,
        String slug,
        String description,
        GalleryCategoryStatus status,
        long imageCount,
        String createdBy,
        Instant createdAt,
        Instant updatedAt
) {}
