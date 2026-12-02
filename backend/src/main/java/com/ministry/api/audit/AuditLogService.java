package com.ministry.api.audit;

import java.util.Map;

public interface AuditLogService {

    void record(
            Long actorUserId,
            String actorEmail,
            AuditAction action,
            AuditTargetType targetType,
            String targetId,
            String summary,
            Map<String, Object> details,
            String ipAddress
    );

    void recordInNewTransaction(
            Long actorUserId,
            String actorEmail,
            AuditAction action,
            AuditTargetType targetType,
            String targetId,
            String summary,
            Map<String, Object> details,
            String ipAddress
    );
}
