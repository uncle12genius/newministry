package com.ministry.api.modules.auth.dto;

import java.time.Instant;
import java.util.Set;

public record InvitationValidationResponse(
        String fullName,
        String email,
        Set<String> roles,
        Instant expiresAt
) {}
