package com.ministry.api.modules.gallery.images.mapper;

import com.ministry.api.modules.gallery.images.dto.GalleryImageResponse;
import com.ministry.api.modules.gallery.images.entity.GalleryImage;
import org.springframework.stereotype.Component;

@Component
public class GalleryImageMapper {

    public GalleryImageResponse toResponse(GalleryImage image, String imageUrl) {
        return new GalleryImageResponse(
                image.getId(),
                image.getCategory().getId(),
                image.getCategory().getSlug(),
                imageUrl,
                image.getOriginalFilename(),
                image.getAltText(),
                image.getCaption(),
                image.getDisplayOrder(),
                image.getUploadedBy(),
                image.getCreatedAt(),
                image.getUpdatedAt()
        );
    }
}
