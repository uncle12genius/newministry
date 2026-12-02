package com.ministry.api.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class AuditLogServiceImpl implements AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogServiceImpl.class);
    private static final String TRACE_ID_KEY = "traceId";

    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public AuditLogServiceImpl(AuditLogRepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void record(
            Long actorUserId,
            String actorEmail,
            AuditAction action,
            AuditTargetType targetType,
            String targetId,
            String summary,
            Map<String, Object> details,
            String ipAddress
    ) {
        persistLog(actorUserId, actorEmail, action, targetType, targetId, summary, details, ipAddress);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordInNewTransaction(
            Long actorUserId,
            String actorEmail,
            AuditAction action,
            AuditTargetType targetType,
            String targetId,
            String summary,
            Map<String, Object> details,
            String ipAddress
    ) {
        persistLog(actorUserId, actorEmail, action, targetType, targetId, summary, details, ipAddress);
    }

    private void persistLog(
            Long actorUserId,
            String actorEmail,
            AuditAction action,
            AuditTargetType targetType,
            String targetId,
            String summary,
            Map<String, Object> details,
            String ipAddress
    ) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setActorEmail(actorEmail != null && !actorEmail.isBlank() ? actorEmail : "SYSTEM");
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setSummary(truncate(summary, 500));
        entry.setDetailsJson(serializeDetails(details));
        entry.setIpAddress(truncate(ipAddress, 45));
        entry.setTraceId(truncate(MDC.get(TRACE_ID_KEY), 64));

        auditLogRepository.save(entry);
    }

    private String serializeDetails(Map<String, Object> details) {
        if (details == null || details.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(details);
        } catch (JsonProcessingException ex) {
            log.warn("Failed to serialize audit details", ex);
            return null;
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
    }
}
