package com.ministry.api.modules.devotions.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.common.util.SlugUtils;
import com.ministry.api.modules.devotions.dto.CreateDevotionRequest;
import com.ministry.api.modules.devotions.dto.DevotionResponse;
import com.ministry.api.modules.devotions.dto.UpdateDevotionRequest;
import com.ministry.api.modules.devotions.dto.UpdateDevotionStatusRequest;
import com.ministry.api.modules.devotions.entity.Devotion;
import com.ministry.api.modules.devotions.entity.DevotionStatus;
import com.ministry.api.modules.devotions.mapper.DevotionMapper;
import com.ministry.api.modules.devotions.repository.DevotionRepository;
import com.ministry.api.security.service.AuthenticatedUser;
import org.jsoup.Jsoup;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class DevotionServiceImpl implements DevotionService {

    private final DevotionRepository devotionRepository;
    private final DevotionMapper mapper;
    private final RichTextSanitizer sanitizer;
    private final AuditLogService auditLogService;

    public DevotionServiceImpl(
            DevotionRepository devotionRepository,
            DevotionMapper mapper,
            RichTextSanitizer sanitizer,
            AuditLogService auditLogService
    ) {
        this.devotionRepository = devotionRepository;
        this.mapper = mapper;
        this.sanitizer = sanitizer;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<DevotionResponse> listAdmin(
            String search, DevotionStatus status, LocalDate fromDate, LocalDate toDate, int page, int size
    ) {
        validateDateRange(fromDate, toDate);
        PageRequest pageable = pageRequest(page, size);
        Page<Devotion> devotions = devotionRepository.searchAdmin(
                normalize(search), status, fromDate, toDate, pageable
        );
        return PageResponse.from(toResponsePage(devotions, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<DevotionResponse> listPublic(
            String search, LocalDate fromDate, LocalDate toDate, int page, int size
    ) {
        validateDateRange(fromDate, toDate);
        PageRequest pageable = pageRequest(page, size);
        Page<Devotion> devotions = devotionRepository.searchPublic(
                DevotionStatus.PUBLISHED,
                Instant.now(),
                LocalDate.now(),
                normalize(search),
                fromDate,
                toDate,
                pageable
        );
        return PageResponse.from(toResponsePage(devotions, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public DevotionResponse getAdmin(Long id) {
        return mapper.toResponse(findDevotion(id));
    }

    @Override
    @Transactional(readOnly = true)
    public DevotionResponse getPublic(String slug) {
        Devotion devotion = devotionRepository.findPublicBySlug(
                        slug, DevotionStatus.PUBLISHED, Instant.now(), LocalDate.now()
                )
                .orElseThrow(() -> new ResourceNotFoundException("Published devotion not found"));
        return mapper.toResponse(devotion);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DevotionResponse> latest(int limit) {
        if (limit < 1 || limit > 100) {
            throw new BadRequestException("limit must be between 1 and 100");
        }
        Page<Devotion> result = devotionRepository.findLatestPublic(
                DevotionStatus.PUBLISHED, Instant.now(), LocalDate.now(),
                PageRequest.of(0, limit)
        );
        return result.getContent().stream().map(mapper::toResponse).toList();
    }

    @Override
    @Transactional
    public DevotionResponse create(CreateDevotionRequest request, AuthenticatedUser actor, String ipAddress) {
        String title = request.title().trim();
        String content = sanitizeAndValidate(request.content());
        String slug = uniqueSlug(title);
        Devotion devotion = new Devotion();
        devotion.setTitle(title);
        devotion.setSlug(slug);
        devotion.setDevotionDate(request.devotionDate());
        devotion.setContent(content);
        devotion.setStatus(DevotionStatus.DRAFT);
        devotion = devotionRepository.saveAndFlush(devotion);
        audit(actor, AuditAction.DEVOTION_CREATED, devotion, "Created devotion " + title, ipAddress);
        return mapper.toResponse(devotion);
    }

    @Override
    @Transactional
    public DevotionResponse update(
            Long id, UpdateDevotionRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        Devotion devotion = findDevotion(id);
        if (devotion.getStatus() == DevotionStatus.ARCHIVED) {
            throw new ConflictException("Restore an archived devotion before editing it");
        }
        String title = request.title().trim();
        String content = sanitizeAndValidate(request.content());
        devotion.setTitle(title);
        devotion.setSlug(uniqueSlug(title, id));
        devotion.setDevotionDate(request.devotionDate());
        devotion.setContent(content);
        devotion = devotionRepository.saveAndFlush(devotion);
        audit(actor, AuditAction.DEVOTION_UPDATED, devotion, "Updated devotion " + title, ipAddress);
        return mapper.toResponse(devotion);
    }

    @Override
    @Transactional
    public DevotionResponse updateStatus(
            Long id, UpdateDevotionStatusRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        Devotion devotion = findDevotion(id);
        DevotionStatus previous = devotion.getStatus();
        DevotionStatus next = request.status();
        if (previous == next) {
            throw new ConflictException("Devotion already has status " + next);
        }

        AuditAction action;
        if (next == DevotionStatus.PUBLISHED) {
            requirePermission(actor, "DEVOTION_PUBLISH");
            if (previous == DevotionStatus.ARCHIVED) {
                throw new ConflictException("Restore an archived devotion before publishing it");
            }
            devotion.setPublishedAt(Instant.now());
            action = AuditAction.DEVOTION_PUBLISHED;
        } else if (next == DevotionStatus.UNPUBLISHED) {
            requirePermission(actor, "DEVOTION_PUBLISH");
            if (previous != DevotionStatus.PUBLISHED) {
                throw new ConflictException("Only a published devotion can be unpublished");
            }
            action = AuditAction.DEVOTION_UNPUBLISHED;
        } else if (next == DevotionStatus.ARCHIVED) {
            requirePermission(actor, "DEVOTION_DELETE");
            action = AuditAction.DEVOTION_ARCHIVED;
        } else {
            requirePermission(actor, "DEVOTION_UPDATE");
            if (previous != DevotionStatus.ARCHIVED) {
                throw new ConflictException("Only archived devotions can be restored to draft");
            }
            action = AuditAction.DEVOTION_RESTORED;
        }

        devotion.setStatus(next);
        devotion = devotionRepository.saveAndFlush(devotion);
        audit(actor, action, devotion,
                "Changed devotion status from " + previous + " to " + next, ipAddress);
        return mapper.toResponse(devotion);
    }

    @Override
    @Transactional
    public void delete(Long id, AuthenticatedUser actor, String ipAddress) {
        Devotion devotion = findDevotion(id);
        if (devotion.getStatus() != DevotionStatus.ARCHIVED) {
            throw new ConflictException("Archive the devotion before permanently deleting it");
        }
        audit(actor, AuditAction.DEVOTION_DELETED, devotion,
                "Permanently deleted devotion " + devotion.getTitle(), ipAddress);
        devotionRepository.delete(devotion);
    }

    private String uniqueSlug(String title) {
        return uniqueSlug(title, null);
    }

    private String uniqueSlug(String title, Long excludedId) {
        String base = SlugUtils.toSlug(title);
        if (base.isBlank()) {
            throw new BadRequestException("Title must contain characters that can form a URL slug");
        }
        String candidate = base;
        int suffix = 2;
        while (excludedId == null
                ? devotionRepository.existsBySlug(candidate)
                : devotionRepository.existsBySlugAndIdNot(candidate, excludedId)) {
            String suffixText = "-" + suffix++;
            candidate = base.substring(0, Math.min(base.length(), 260 - suffixText.length())) + suffixText;
        }
        return candidate;
    }

    private String sanitizeAndValidate(String rawContent) {
        String content = sanitizer.sanitize(rawContent);
        if (Jsoup.parse(content).text().isBlank()) {
            throw new BadRequestException("Devotion content must include supported text or formatting");
        }
        if (content.length() > 100000) {
            throw new BadRequestException("Sanitized devotion content exceeds 100000 characters");
        }
        return content;
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("fromDate must not be after toDate");
        }
    }

    private PageRequest pageRequest(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("page must be non-negative and size must be between 1 and 100");
        }
        return PageRequest.of(page, size);
    }

    private Page<DevotionResponse> toResponsePage(Page<Devotion> devotions, PageRequest pageable) {
        return new PageImpl<>(
                devotions.getContent().stream().map(mapper::toResponse).toList(),
                pageable,
                devotions.getTotalElements()
        );
    }

    private Devotion findDevotion(Long id) {
        return devotionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Devotion not found"));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void requirePermission(AuthenticatedUser actor, String permission) {
        if (actor == null || !actor.getPermissions().contains(permission)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Missing required permission: " + permission
            );
        }
    }

    private void audit(
            AuthenticatedUser actor,
            AuditAction action,
            Devotion devotion,
            String summary,
            String ipAddress
    ) {
        auditLogService.record(
                actor.getId(),
                actor.getUsername(),
                action,
                AuditTargetType.DEVOTION,
                devotion.getId().toString(),
                summary,
                Map.of(
                        "title", devotion.getTitle(),
                        "slug", devotion.getSlug(),
                        "status", devotion.getStatus().name(),
                        "devotionDate", devotion.getDevotionDate().toString()
                ),
                ipAddress
        );
    }

}
