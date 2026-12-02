package com.ministry.api.modules.roles.dto;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public record RoleDetailResponse(
        Long id,
        String name,
        String description,
        boolean system,
        Set<String> permissions,
        List<RoleSummaryUserDto> assignedUsers,
        Instant createdAt,
        Instant updatedAt
) {}
