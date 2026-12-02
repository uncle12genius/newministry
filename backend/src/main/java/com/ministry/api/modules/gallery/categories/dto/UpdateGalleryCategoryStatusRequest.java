package com.ministry.api.modules.gallery.categories.dto;

import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateGalleryCategoryStatusRequest(
        @NotNull GalleryCategoryStatus status
) {}
