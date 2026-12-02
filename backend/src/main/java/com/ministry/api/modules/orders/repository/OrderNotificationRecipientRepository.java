package com.ministry.api.modules.orders.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class OrderNotificationRecipientRepository {

    private final JdbcTemplate jdbcTemplate;

    public OrderNotificationRecipientRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<String> findActivePaymentReviewers() {
        return jdbcTemplate.queryForList("""
                SELECT DISTINCT u.email
                FROM users u
                JOIN user_roles ur ON ur.user_id = u.id
                JOIN role_permissions rp ON rp.role_id = ur.role_id
                JOIN permissions p ON p.id = rp.permission_id
                WHERE u.status = 'ACTIVE' AND p.code = 'PAYMENT_VERIFY'
                ORDER BY u.email
                """, String.class);
    }
}
