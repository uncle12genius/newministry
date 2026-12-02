package com.ministry.api.modules.gallery.images.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record ReorderGalleryImagesRequest(
        @NotEmpty List<Long> imageIds
) {}
