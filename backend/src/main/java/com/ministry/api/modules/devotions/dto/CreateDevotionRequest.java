package com.ministry.api.modules.devotions.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CreateDevotionRequest(
        @NotBlank @Size(max = 240) String title,
        @NotNull LocalDate devotionDate,
        @NotBlank @Size(max = 100000) String content
) {}
