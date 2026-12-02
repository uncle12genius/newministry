package com.ministry.api.modules.orders.repository;

import com.ministry.api.modules.orders.entity.OrderStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Collection;

public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, Long> {
    List<OrderStatusHistory> findAllByOrderIdOrderByCreatedAtAsc(Long orderId);

    List<OrderStatusHistory> findAllByOrderIdInOrderByCreatedAtAsc(Collection<Long> orderIds);
}
