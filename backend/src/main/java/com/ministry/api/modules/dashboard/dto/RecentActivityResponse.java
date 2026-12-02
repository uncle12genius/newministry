package com.ministry.api.modules.dashboard.dto;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditTargetType;

import java.time.Instant;

public record RecentActivityResponse(
        Long id,
        String actorEmail,
        AuditAction action,
        AuditTargetType targetType,
        String targetId,
        String summary,
        Instant createdAt
) {}
