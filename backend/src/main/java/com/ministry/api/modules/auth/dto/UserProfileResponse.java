package com.ministry.api.modules.auth.dto;

import com.ministry.api.modules.users.AccountStatus;

import java.time.Instant;
import java.util.Set;

public record UserProfileResponse(
        Long id,
        String fullName,
        String email,
        AccountStatus status,
        Set<String> roles,
        Set<String> permissions,
        Instant emailVerifiedAt,
        Instant lastLoginAt,
        Instant createdAt,
        Instant updatedAt
) {}
