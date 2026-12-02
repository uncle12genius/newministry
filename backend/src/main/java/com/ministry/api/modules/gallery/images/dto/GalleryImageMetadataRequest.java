package com.ministry.api.modules.gallery.images.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GalleryImageMetadataRequest(
        @NotBlank @Size(max = 500) String altText,
        @Size(max = 1000) String caption
) {}
