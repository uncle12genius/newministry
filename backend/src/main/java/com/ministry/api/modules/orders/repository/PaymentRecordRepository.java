package com.ministry.api.modules.orders.repository;

import com.ministry.api.modules.orders.entity.PaymentRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.Collection;
import java.util.List;

public interface PaymentRecordRepository extends JpaRepository<PaymentRecord, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM PaymentRecord p
            WHERE p.order.id = :orderId
            ORDER BY p.createdAt DESC
            """)
    java.util.List<PaymentRecord> findByOrderIdForUpdate(@Param("orderId") Long orderId);

    boolean existsByVerifiedReferenceHash(String hash);

    Optional<PaymentRecord> findFirstByOrderIdOrderByCreatedAtDesc(Long orderId);

    List<PaymentRecord> findAllByOrderIdInOrderByCreatedAtDesc(Collection<Long> orderIds);
}
