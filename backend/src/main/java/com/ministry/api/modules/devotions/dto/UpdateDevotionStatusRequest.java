package com.ministry.api.modules.devotions.dto;

import com.ministry.api.modules.devotions.entity.DevotionStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateDevotionStatusRequest(@NotNull DevotionStatus status) {}
