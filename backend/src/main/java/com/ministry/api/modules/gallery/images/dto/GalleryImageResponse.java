package com.ministry.api.modules.gallery.images.dto;

import java.time.Instant;

public record GalleryImageResponse(
        Long id,
        Long categoryId,
        String categorySlug,
        String imageUrl,
        String originalFilename,
        String altText,
        String caption,
        int displayOrder,
        String uploadedBy,
        Instant createdAt,
        Instant updatedAt
) {}
