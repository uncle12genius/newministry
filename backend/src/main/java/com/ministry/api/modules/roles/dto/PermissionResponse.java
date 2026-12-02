package com.ministry.api.modules.roles.dto;

import com.ministry.api.modules.roles.PermissionCode;

public record PermissionResponse(
        Long id,
        PermissionCode code,
        String description
) {}
