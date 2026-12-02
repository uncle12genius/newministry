package com.ministry.api.modules.orders.repository;

import com.ministry.api.modules.orders.entity.Order;
import com.ministry.api.modules.orders.entity.OrderStatus;
import com.ministry.api.modules.orders.entity.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM CustomerOrder o WHERE o.idempotencyKey = :key")
    Optional<Order> findByIdempotencyKeyForUpdate(@Param("key") String key);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM CustomerOrder o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o FROM CustomerOrder o
            WHERE o.orderStatus = :pending
              AND o.paymentStatus = :awaiting
              AND o.reservationExpiresAt <= :now
              AND o.stockReleasedAt IS NULL
            ORDER BY o.reservationExpiresAt
            """)
    java.util.List<Order> findExpiredReservationsForUpdate(
            @Param("pending") OrderStatus pending,
            @Param("awaiting") PaymentStatus awaiting,
            @Param("now") Instant now,
            Pageable pageable
    );

    @Query(value = """
            SELECT o FROM CustomerOrder o
            WHERE (:status IS NULL OR o.orderStatus = :status)
              AND (:paymentStatus IS NULL OR o.paymentStatus = :paymentStatus)
              AND (:search IS NULL OR LOWER(o.orderReference) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customerFullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customerEmail) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY o.createdAt DESC, o.id DESC
            """,
            countQuery = """
            SELECT COUNT(o) FROM CustomerOrder o
            WHERE (:status IS NULL OR o.orderStatus = :status)
              AND (:paymentStatus IS NULL OR o.paymentStatus = :paymentStatus)
              AND (:search IS NULL OR LOWER(o.orderReference) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customerFullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(o.customerEmail) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Order> search(
            @Param("search") String search,
            @Param("status") OrderStatus status,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            Pageable pageable
    );
}
