package com.ministry.api.modules.roles.dto;

import com.ministry.api.modules.roles.PermissionCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record CreateRoleRequest(
        @NotBlank(message = "Role name is required")
        @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_ ]*$", message = "Role name contains unsupported characters")
        @Size(min = 3, max = 50, message = "Role name must be between 3 and 50 characters")
        String name,

        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description,

        @NotEmpty(message = "At least one permission must be selected")
        Set<PermissionCode> permissions
) {}
