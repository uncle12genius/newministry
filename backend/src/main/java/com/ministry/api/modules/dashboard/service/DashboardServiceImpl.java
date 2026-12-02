package com.ministry.api.modules.dashboard.service;

import com.ministry.api.audit.AuditLog;
import com.ministry.api.audit.AuditLogRepository;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.modules.dashboard.dto.DashboardStatisticsResponse;
import com.ministry.api.modules.dashboard.dto.BookCategoryDistributionResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyOrderStatisticResponse;
import com.ministry.api.modules.dashboard.dto.MonthlyRevenueResponse;
import com.ministry.api.modules.dashboard.dto.OrderStatusDistributionResponse;
import com.ministry.api.modules.dashboard.dto.RecentOrderResponse;
import com.ministry.api.modules.dashboard.dto.RecentActivityResponse;
import com.ministry.api.modules.dashboard.repository.DashboardReadRepository;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardServiceImpl implements DashboardService {

    private static final List<String> UNAVAILABLE_METRICS = List.of("totalPublishedYouTubeSermons");

    private final DashboardReadRepository dashboardReadRepository;
    private final AuditLogRepository auditLogRepository;

    public DashboardServiceImpl(
            DashboardReadRepository dashboardReadRepository,
            AuditLogRepository auditLogRepository
    ) {
        this.dashboardReadRepository = dashboardReadRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardStatisticsResponse getStatistics(AuthenticatedUser user) {
        Map<String, Long> statistics = new LinkedHashMap<>();
        Map<String, BigDecimal> monetaryStatistics = new LinkedHashMap<>();
        if (user.getPermissions().contains("BOOK_VIEW")) {
            statistics.putAll(dashboardReadRepository.getBookStatistics());
        }
        if (user.getPermissions().contains("BOOK_CATEGORY_VIEW")) {
            statistics.put("totalBookCategories", dashboardReadRepository.countBookCategories());
        }
        if (user.getPermissions().contains("ORDER_VIEW")) {
            statistics.putAll(dashboardReadRepository.getOrderStatistics());
        }
        if (user.getPermissions().contains("PAYMENT_VERIFY")) {
            monetaryStatistics.put("totalVerifiedSalesRevenue", dashboardReadRepository.getVerifiedRevenue());
        }
        if (user.getPermissions().contains("DEVOTION_VIEW")) {
            statistics.put("totalPublishedDailyDevotions", dashboardReadRepository.countPublishedDevotions());
        }
        if (user.getPermissions().contains("GALLERY_VIEW")) {
            statistics.put("totalGalleryCategories", dashboardReadRepository.countGalleryCategories());
            statistics.put("totalGalleryImages", dashboardReadRepository.countGalleryImages());
        }
        if (user.getRoles().contains("SUPER_ADMIN") && user.getPermissions().contains("USER_VIEW")) {
            statistics.putAll(dashboardReadRepository.getAdministrativeUserStatistics());
            if (user.getPermissions().contains("USER_INVITE")) {
                statistics.put("totalPendingInvitations", dashboardReadRepository.countPendingInvitations());
            }
        }
        return new DashboardStatisticsResponse(statistics, monetaryStatistics, UNAVAILABLE_METRICS);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookCategoryDistributionResponse> getBookDistributionByCategory() {
        return dashboardReadRepository.getBookDistributionByCategory();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MonthlyOrderStatisticResponse> getMonthlyOrders(LocalDate from, LocalDate to) {
        LocalDate[] range = normalizeDateRange(from, to);
        return dashboardReadRepository.getMonthlyOrders(range[0], range[1]);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MonthlyRevenueResponse> getMonthlyVerifiedRevenue(LocalDate from, LocalDate to) {
        LocalDate[] range = normalizeDateRange(from, to);
        return dashboardReadRepository.getMonthlyVerifiedRevenue(range[0], range[1]);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderStatusDistributionResponse> getOrderStatusDistribution() {
        return dashboardReadRepository.getOrderStatusDistribution();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecentOrderResponse> getRecentOrders(int limit) {
        return dashboardReadRepository.getRecentOrders(Math.max(1, Math.min(limit, 100)));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecentActivityResponse> getRecentActivities(
            Instant fromDate, Instant toDate, int page, int size
    ) {
        if (fromDate != null && toDate != null && !fromDate.isBefore(toDate)) {
            throw new BadRequestException("fromDate must be earlier than toDate");
        }
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        return PageResponse.from(auditLogRepository.findRecentActivities(fromDate, toDate, pageable)
                .map(this::toRecentActivity));
    }

    private RecentActivityResponse toRecentActivity(AuditLog auditLog) {
        return new RecentActivityResponse(
                auditLog.getId(),
                auditLog.getActorEmail(),
                auditLog.getAction(),
                auditLog.getTargetType(),
                auditLog.getTargetId(),
                auditLog.getSummary(),
                auditLog.getCreatedAt()
        );
    }

    private LocalDate[] normalizeDateRange(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusMonths(11).withDayOfMonth(1) : from;
        if (start.isAfter(end)) {
            throw new BadRequestException("from must not be after to");
        }
        if (ChronoUnit.DAYS.between(start, end) > 1827) {
            throw new BadRequestException("Date range must not exceed five years");
        }
        return new LocalDate[]{start, end};
    }
}
