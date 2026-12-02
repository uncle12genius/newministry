package com.ministry.api.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
        @NotBlank(message = "Email address is required")
        @Email(message = "Provide a valid email address")
        @Size(max = 150, message = "Email address must not exceed 150 characters")
        String email
) {}
