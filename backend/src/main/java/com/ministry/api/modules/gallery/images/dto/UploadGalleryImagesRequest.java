package com.ministry.api.modules.gallery.images.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record UploadGalleryImagesRequest(
        @NotEmpty List<@Valid GalleryImageMetadataRequest> images
) {}
