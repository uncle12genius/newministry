package com.ministry.api.modules.invitations.dto;

import com.ministry.api.modules.invitations.EmailDeliveryStatus;
import com.ministry.api.modules.invitations.InvitationStatus;

import java.time.Instant;
import java.util.Set;

public record InvitationResponse(
        Long id,
        Long userId,
        String fullName,
        String email,
        InvitationStatus status,
        Set<String> roles,
        Instant expiresAt,
        Instant acceptedAt,
        Instant revokedAt,
        EmailDeliveryStatus emailDeliveryStatus,
        int emailDeliveryAttempts,
        String emailLastError,
        Instant emailSentAt,
        Instant createdAt
) {}
