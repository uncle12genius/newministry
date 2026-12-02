package com.ministry.api.modules.orders.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.modules.orders.dto.PaymentInstructionsResponse;
import com.ministry.api.modules.orders.dto.PaymentSettingsEntryRequest;
import com.ministry.api.modules.orders.dto.PaymentSettingsRequest;
import com.ministry.api.modules.orders.dto.PaymentSettingsResponse;
import com.ministry.api.modules.orders.entity.PaymentMethod;
import com.ministry.api.modules.orders.entity.PaymentSettings;
import com.ministry.api.modules.orders.repository.PaymentSettingsRepository;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PaymentInstructionService {

    private final PaymentSettingsRepository settingsRepository;
    private final AuditLogService auditLogService;

    public PaymentInstructionService(
            PaymentSettingsRepository settingsRepository,
            AuditLogService auditLogService
    ) {
        this.settingsRepository = settingsRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<PaymentInstructionsResponse> publicInstructions() {
        return settingsRepository.findAllByEnabledTrueOrderByMethodAsc().stream()
                .map(this::toPublicResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentSettingsResponse> adminSettings() {
        return settingsRepository.findAllByOrderByMethodAsc().stream()
                .map(this::toAdminResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public void requireEnabled(PaymentMethod method) {
        PaymentSettings settings = settingsRepository.findByMethod(method)
                .orElseThrow(() -> new ConflictException("Selected payment method is not configured"));
        if (!settings.isEnabled() || settings.getPublicInstructions().isBlank()) {
            throw new ConflictException("Selected payment method is currently unavailable");
        }
    }

    @Transactional
    public List<PaymentSettingsResponse> update(
            PaymentSettingsRequest request,
            AuthenticatedUser actor,
            String ipAddress
    ) {
        Set<PaymentMethod> seen = EnumSet.noneOf(PaymentMethod.class);
        for (PaymentSettingsEntryRequest entry : request.methods()) {
            if (!seen.add(entry.method())) {
                throw new BadRequestException("Each payment method may appear only once");
            }
            if (entry.enabled() && entry.publicInstructions().isBlank()) {
                throw new BadRequestException("Enabled payment methods require public payment instructions");
            }
        }

        for (PaymentSettingsEntryRequest entry : request.methods()) {
            PaymentSettings settings = settingsRepository.findByMethod(entry.method())
                    .orElseThrow(() -> new ConflictException("Unknown payment method"));
            settings.setDisplayName(entry.displayName().trim());
            settings.setPublicInstructions(entry.publicInstructions().trim());
            settings.setAccountName(entry.accountName() == null ? null : entry.accountName().trim());
            settings.setEnabled(entry.enabled());
            settings.setUpdatedBy(actor.getUsername());
            settings.setUpdatedAt(java.time.Instant.now());
            settingsRepository.save(settings);
        }
        auditLogService.record(
                actor.getId(),
                actor.getUsername(),
                AuditAction.PAYMENT_SETTINGS_UPDATED,
                AuditTargetType.PAYMENT_SETTINGS,
                "payment-methods",
                "Updated public payment instructions",
                Map.of("methodsUpdated", seen.stream().map(Enum::name).sorted().toList()),
                ipAddress
        );
        return adminSettings();
    }

    private PaymentInstructionsResponse toPublicResponse(PaymentSettings settings) {
        return new PaymentInstructionsResponse(
                settings.getMethod(),
                settings.getDisplayName(),
                settings.getPublicInstructions(),
                settings.getAccountName()
        );
    }

    private PaymentSettingsResponse toAdminResponse(PaymentSettings settings) {
        return new PaymentSettingsResponse(
                settings.getMethod(),
                settings.getDisplayName(),
                settings.getPublicInstructions(),
                settings.getAccountName(),
                settings.isEnabled(),
                settings.getUpdatedBy(),
                settings.getUpdatedAt()
        );
    }
}
