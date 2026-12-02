package com.ministry.api.modules.gallery.categories.mapper;

import com.ministry.api.modules.gallery.categories.dto.GalleryCategoryResponse;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategory;
import org.springframework.stereotype.Component;

@Component
public class GalleryCategoryMapper {

    public GalleryCategoryResponse toResponse(GalleryCategory category, Long imageCount) {
        return new GalleryCategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.getStatus(),
                imageCount == null ? 0 : imageCount,
                category.getCreatedBy(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }
}
