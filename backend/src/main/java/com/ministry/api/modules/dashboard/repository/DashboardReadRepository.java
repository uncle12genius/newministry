package com.ministry.api.modules.dashboard.repository;

import com.ministry.api.modules.dashboard.dto.BookCategoryDistributionResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyOrderStatisticResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyRevenueResponse;
import com.ministry.api.modules.dashboard.dto.OrderStatusDistributionResponse;
import com.ministry.api.modules.dashboard.dto.RecentOrderResponse;
import com.ministry.api.modules.orders.entity.OrderStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Repository
public class DashboardReadRepository {

    private final JdbcTemplate jdbcTemplate;

    public DashboardReadRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Long> getAdministrativeUserStatistics() {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) AS total_users,
                       COALESCE(SUM(CASE WHEN status = 'ACTIVE' THEN 1 ELSE 0 END), 0) AS active_users,
                       COALESCE(SUM(CASE WHEN status = 'SUSPENDED' THEN 1 ELSE 0 END), 0) AS suspended_users
                FROM users
                """, (rs, rowNum) -> {
            Map<String, Long> statistics = new LinkedHashMap<>();
            statistics.put("totalAdministrativeUsers", rs.getLong("total_users"));
            statistics.put("totalActiveUsers", rs.getLong("active_users"));
            statistics.put("totalSuspendedUsers", rs.getLong("suspended_users"));
            return statistics;
        });
    }

    public long countPendingInvitations() {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM user_invitations
                WHERE status = 'PENDING' AND expires_at > CURRENT_TIMESTAMP(6)
                """, Long.class);
        return count == null ? 0L : count;
    }

    public Map<String, Long> getBookStatistics() {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) AS total_books,
                       COALESCE(SUM(CASE WHEN format = 'PHYSICAL'
                                         THEN available_quantity ELSE 0 END), 0) AS available_stock
                FROM books
                WHERE status <> 'ARCHIVED'
                """, (rs, rowNum) -> {
            Map<String, Long> statistics = new LinkedHashMap<>();
            statistics.put("totalBooks", rs.getLong("total_books"));
            statistics.put("totalAvailableBookStock", rs.getLong("available_stock"));
            return statistics;
        });
    }

    public long countBookCategories() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM book_categories", Long.class);
        return count == null ? 0L : count;
    }

    public long countGalleryCategories() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gallery_categories", Long.class);
        return count == null ? 0L : count;
    }

    public long countGalleryImages() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM gallery_images", Long.class);
        return count == null ? 0L : count;
    }

    public long countPublishedDevotions() {
        Long count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM devotions
                WHERE status = 'PUBLISHED'
                  AND published_at <= CURRENT_TIMESTAMP(6)
                  AND devotion_date <= CURRENT_DATE()
                """, Long.class);
        return count == null ? 0L : count;
    }

    public List<BookCategoryDistributionResponse> getBookDistributionByCategory() {
        return jdbcTemplate.query("""
                SELECT c.id AS category_id, c.name AS category_name,
                       COUNT(b.id) AS book_count
                FROM book_categories c
                LEFT JOIN books b ON b.category_id = c.id AND b.status <> 'ARCHIVED'
                GROUP BY c.id, c.name
                ORDER BY c.name
                """, (rs, rowNum) -> new BookCategoryDistributionResponse(
                rs.getLong("category_id"),
                rs.getString("category_name"),
                rs.getLong("book_count")
        ));
    }

    public Map<String, Long> getOrderStatistics() {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) AS total_orders,
                       COALESCE(SUM(CASE WHEN order_status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_orders,
                       COALESCE(SUM(CASE WHEN order_status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completed_orders
                FROM orders
                """, (rs, rowNum) -> {
            Map<String, Long> statistics = new LinkedHashMap<>();
            statistics.put("totalOrders", rs.getLong("total_orders"));
            statistics.put("totalPendingOrders", rs.getLong("pending_orders"));
            statistics.put("totalCompletedOrders", rs.getLong("completed_orders"));
            return statistics;
        });
    }

    public BigDecimal getVerifiedRevenue() {
        BigDecimal amount = jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(total), 0.00)
                FROM orders
                WHERE payment_status = 'PAID'
                """, BigDecimal.class);
        return amount == null ? BigDecimal.ZERO : amount;
    }

    public List<MonthlyOrderStatisticResponse> getMonthlyOrders(LocalDate from, LocalDate to) {
        return jdbcTemplate.query("""
                SELECT DATE_FORMAT(created_at, '%Y-%m') AS month,
                       COUNT(*) AS total_orders,
                       SUM(CASE WHEN order_status = 'PENDING' THEN 1 ELSE 0 END) AS pending_orders,
                       SUM(CASE WHEN order_status = 'COMPLETED' THEN 1 ELSE 0 END) AS completed_orders
                FROM orders
                WHERE created_at >= ? AND created_at < ?
                GROUP BY DATE_FORMAT(created_at, '%Y-%m')
                ORDER BY month
                """, (rs, rowNum) -> new MonthlyOrderStatisticResponse(
                rs.getString("month"), rs.getLong("total_orders"),
                rs.getLong("pending_orders"), rs.getLong("completed_orders")
        ), from.atStartOfDay(java.time.ZoneOffset.UTC).toInstant(),
                to.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant());
    }

    public List<MonthlyRevenueResponse> getMonthlyVerifiedRevenue(LocalDate from, LocalDate to) {
        return jdbcTemplate.query("""
                SELECT DATE_FORMAT(p.reviewed_at, '%Y-%m') AS month,
                       COALESCE(SUM(o.total), 0.00) AS verified_revenue
                FROM payment_records p
                JOIN orders o ON o.id = p.order_id
                WHERE p.status = 'PAID'
                  AND p.reviewed_at >= ? AND p.reviewed_at < ?
                GROUP BY DATE_FORMAT(p.reviewed_at, '%Y-%m')
                ORDER BY month
                """, (rs, rowNum) -> new MonthlyRevenueResponse(
                rs.getString("month"), rs.getBigDecimal("verified_revenue")
        ), from.atStartOfDay(java.time.ZoneOffset.UTC).toInstant(),
                to.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant());
    }

    public List<OrderStatusDistributionResponse> getOrderStatusDistribution() {
        return jdbcTemplate.query("""
                SELECT order_status, COUNT(*) AS order_count
                FROM orders
                GROUP BY order_status
                ORDER BY order_status
                """, (rs, rowNum) -> new OrderStatusDistributionResponse(
                OrderStatus.valueOf(rs.getString("order_status")),
                rs.getLong("order_count")
        ));
    }

    public List<RecentOrderResponse> getRecentOrders(int limit) {
        return jdbcTemplate.query("""
                SELECT order_reference, customer_full_name, customer_email, total,
                       order_status, payment_status, created_at
                FROM orders
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """, (rs, rowNum) -> new RecentOrderResponse(
                rs.getString("order_reference"),
                rs.getString("customer_full_name"),
                rs.getString("customer_email"),
                rs.getBigDecimal("total"),
                OrderStatus.valueOf(rs.getString("order_status")),
                com.ministry.api.modules.orders.entity.PaymentStatus.valueOf(rs.getString("payment_status")),
                rs.getTimestamp("created_at").toInstant()
        ), limit);
    }
}
