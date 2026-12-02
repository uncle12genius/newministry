package com.ministry.api.modules.orders.repository;

import com.ministry.api.modules.orders.entity.PaymentMethod;
import com.ministry.api.modules.orders.entity.PaymentSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentSettingsRepository extends JpaRepository<PaymentSettings, Long> {
    List<PaymentSettings> findAllByOrderByMethodAsc();
    List<PaymentSettings> findAllByEnabledTrueOrderByMethodAsc();
    Optional<PaymentSettings> findByMethod(PaymentMethod method);
}
