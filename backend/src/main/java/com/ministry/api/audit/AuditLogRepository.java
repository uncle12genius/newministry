package com.ministry.api.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    Page<AuditLog> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(
            AuditTargetType targetType,
            String targetId,
            Pageable pageable
    );

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:fromDate IS NULL OR a.createdAt >= :fromDate)
              AND (:toDate IS NULL OR a.createdAt < :toDate)
            ORDER BY a.createdAt DESC
            """)
    Page<AuditLog> findRecentActivities(
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            Pageable pageable
    );
}
