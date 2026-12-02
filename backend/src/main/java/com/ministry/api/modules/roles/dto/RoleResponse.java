package com.ministry.api.modules.roles.dto;

import java.time.Instant;
import java.util.Set;

public record RoleResponse(
        Long id,
        String name,
        String description,
        boolean system,
        long assignedUsersCount,
        Set<String> permissions,
        Instant createdAt,
        Instant updatedAt
) {}
