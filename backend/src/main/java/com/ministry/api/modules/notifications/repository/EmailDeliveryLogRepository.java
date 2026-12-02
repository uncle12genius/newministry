package com.ministry.api.modules.notifications.repository;

import com.ministry.api.modules.notifications.EmailDeliveryStatus;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.notifications.entity.EmailDeliveryLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmailDeliveryLogRepository extends JpaRepository<EmailDeliveryLog, Long> {
    boolean existsByRelatedOrderIdAndNotificationType(Long orderId, NotificationType notificationType);
    boolean existsByRelatedOrderIdAndNotificationTypeAndDeliveryStatusIn(
            Long orderId, NotificationType notificationType, Collection<EmailDeliveryStatus> statuses
    );
    Page<EmailDeliveryLog> findByRelatedOrderIdOrderByCreatedAtDesc(Long orderId, Pageable pageable);
    Page<EmailDeliveryLog> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Modifying
    @Query(value = """
            INSERT INTO email_delivery_logs (
                idempotency_key, notification_type, recipient, related_order_id,
                related_invitation_id, payload_encrypted, delivery_status, attempt_count,
                next_attempt_at, created_at, updated_at
            ) VALUES (
                :idempotencyKey, :notificationType, :recipient, :orderId,
                :invitationId, :payload, 'PENDING', 0, :now, :now, :now
            )
            ON DUPLICATE KEY UPDATE id = id
            """, nativeQuery = true)
    int enqueueIfAbsent(
            @Param("idempotencyKey") String idempotencyKey,
            @Param("notificationType") String notificationType,
            @Param("recipient") String recipient,
            @Param("orderId") Long orderId,
            @Param("invitationId") Long invitationId,
            @Param("payload") String payload,
            @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE EmailDeliveryLog d
               SET d.deliveryStatus = :processing,
                   d.attemptCount = d.attemptCount + 1,
                   d.lastAttemptAt = :now,
                   d.updatedAt = :now
             WHERE d.id = :id
               AND (
                    (d.deliveryStatus = :pending AND d.nextAttemptAt <= :now)
                    OR (d.deliveryStatus = :failed AND d.nextAttemptAt <= :now AND d.attemptCount < :maxAttempts)
                    OR (d.deliveryStatus = :processing AND d.updatedAt <= :staleBefore
                        AND d.attemptCount < :maxAttempts)
               )
            """)
    int claim(
            @Param("id") Long id,
            @Param("now") Instant now,
            @Param("staleBefore") Instant staleBefore,
            @Param("maxAttempts") int maxAttempts,
            @Param("processing") EmailDeliveryStatus processing,
            @Param("pending") EmailDeliveryStatus pending,
            @Param("failed") EmailDeliveryStatus failed
    );

    @Modifying
    @Query("""
            UPDATE EmailDeliveryLog d
               SET d.deliveryStatus = :failed,
                   d.nextAttemptAt = :now,
                   d.updatedAt = :now,
                   d.lastErrorCode = 'WORKER_LEASE_EXHAUSTED',
                   d.lastErrorMessage = 'Delivery worker stopped before recording an outcome.'
             WHERE d.deliveryStatus = :processing
               AND d.updatedAt <= :staleBefore
               AND d.attemptCount >= :maxAttempts
            """)
    int failExhaustedLeases(
            @Param("processing") EmailDeliveryStatus processing,
            @Param("failed") EmailDeliveryStatus failed,
            @Param("now") Instant now,
            @Param("staleBefore") Instant staleBefore,
            @Param("maxAttempts") int maxAttempts
    );

    @Query("""
            SELECT d.id FROM EmailDeliveryLog d
             WHERE (d.deliveryStatus = :pending AND d.nextAttemptAt <= :now)
                OR (d.deliveryStatus = :failed AND d.nextAttemptAt <= :now AND d.attemptCount < :maxAttempts)
                OR (d.deliveryStatus = :processing AND d.updatedAt <= :staleBefore
                    AND d.attemptCount < :maxAttempts)
             ORDER BY d.createdAt ASC
            """)
    List<Long> findWork(
            @Param("now") Instant now,
            @Param("maxAttempts") int maxAttempts,
            @Param("processing") EmailDeliveryStatus processing,
            @Param("pending") EmailDeliveryStatus pending,
            @Param("failed") EmailDeliveryStatus failed,
            @Param("staleBefore") Instant staleBefore,
            Pageable pageable
    );

    Optional<EmailDeliveryLog> findByIdAndDeliveryStatus(Long id, EmailDeliveryStatus status);

    @Modifying
    @Query("""
            UPDATE EmailDeliveryLog d
               SET d.deliveryStatus = :cancelled,
                   d.updatedAt = :now,
                   d.payloadEncrypted = null,
                   d.lastErrorCode = 'INVITATION_INVALIDATED',
                   d.lastErrorMessage = 'Invitation is no longer active.'
             WHERE d.relatedInvitationId = :invitationId
               AND d.notificationType = :type
               AND d.deliveryStatus IN :statuses
            """)
    int cancelInvitationDeliveries(
            @Param("invitationId") Long invitationId,
            @Param("type") NotificationType type,
            @Param("statuses") Collection<EmailDeliveryStatus> statuses,
            @Param("cancelled") EmailDeliveryStatus cancelled,
            @Param("now") Instant now
    );
}
