package com.ministry.api.modules.gallery.categories.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.common.util.SlugUtils;
import com.ministry.api.modules.gallery.categories.dto.CreateGalleryCategoryRequest;
import com.ministry.api.modules.gallery.categories.dto.GalleryCategoryResponse;
import com.ministry.api.modules.gallery.categories.dto.UpdateGalleryCategoryRequest;
import com.ministry.api.modules.gallery.categories.dto.UpdateGalleryCategoryStatusRequest;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategory;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;
import com.ministry.api.modules.gallery.categories.mapper.GalleryCategoryMapper;
import com.ministry.api.modules.gallery.categories.repository.GalleryCategoryRepository;
import com.ministry.api.modules.gallery.categories.repository.GalleryImageCountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class GalleryCategoryServiceImpl implements GalleryCategoryService {

    private final GalleryCategoryRepository categoryRepository;
    private final GalleryImageCountRepository imageCountRepository;
    private final GalleryCategoryMapper mapper;
    private final AuditLogService auditLogService;

    public GalleryCategoryServiceImpl(
            GalleryCategoryRepository categoryRepository,
            GalleryImageCountRepository imageCountRepository,
            GalleryCategoryMapper mapper,
            AuditLogService auditLogService
    ) {
        this.categoryRepository = categoryRepository;
        this.imageCountRepository = imageCountRepository;
        this.mapper = mapper;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<GalleryCategoryResponse> listAdminCategories(
            String search, GalleryCategoryStatus status, int page, int size
    ) {
        validatePage(page, size);
        PageRequest pageable = PageRequest.of(page, size);
        Page<GalleryCategory> categories = categoryRepository.search(
                normalize(search), status, pageable
        );
        Map<Long, Long> counts = imageCounts(categories.getContent());
        Page<GalleryCategoryResponse> responses = new PageImpl<>(
                categories.getContent().stream()
                        .map(category -> mapper.toResponse(category, counts.get(category.getId())))
                        .toList(),
                pageable,
                categories.getTotalElements()
        );
        return PageResponse.from(responses);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GalleryCategoryResponse> listPublicCategories() {
        List<GalleryCategory> categories =
                categoryRepository.findAllByStatusOrderByNameAsc(GalleryCategoryStatus.ACTIVE);
        Map<Long, Long> counts = imageCounts(categories);
        return categories.stream()
                .map(category -> mapper.toResponse(category, counts.get(category.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public GalleryCategoryResponse getCategory(Long id) {
        GalleryCategory category = findCategory(id);
        return mapper.toResponse(category, imageCounts(List.of(category)).get(category.getId()));
    }

    @Override
    @Transactional
    public GalleryCategoryResponse createCategory(
            CreateGalleryCategoryRequest request, Long actorId, String actorEmail, String ipAddress
    ) {
        String name = request.name().trim();
        String slug = SlugUtils.toSlug(name);
        ensureUnique(name, slug, null);

        GalleryCategory category = new GalleryCategory();
        category.setName(name);
        category.setSlug(slug);
        category.setDescription(normalize(request.description()));
        category.setStatus(GalleryCategoryStatus.ACTIVE);
        category = saveCategory(category);
        recordAudit(actorId, actorEmail, AuditAction.GALLERY_CATEGORY_CREATED, category,
                "Created gallery category " + name, ipAddress);
        return mapper.toResponse(category, 0L);
    }

    @Override
    @Transactional
    public GalleryCategoryResponse updateCategory(
            Long id,
            UpdateGalleryCategoryRequest request,
            Long actorId,
            String actorEmail,
            String ipAddress
    ) {
        GalleryCategory category = findCategory(id);
        String name = request.name().trim();
        String slug = SlugUtils.toSlug(name);
        ensureUnique(name, slug, id);

        category.setName(name);
        category.setSlug(slug);
        category.setDescription(normalize(request.description()));
        category = saveCategory(category);
        recordAudit(actorId, actorEmail, AuditAction.GALLERY_CATEGORY_UPDATED, category,
                "Updated gallery category " + name, ipAddress);
        return mapper.toResponse(category, imageCounts(List.of(category)).get(category.getId()));
    }

    @Override
    @Transactional
    public GalleryCategoryResponse updateCategoryStatus(
            Long id,
            UpdateGalleryCategoryStatusRequest request,
            Long actorId,
            String actorEmail,
            String ipAddress
    ) {
        GalleryCategory category = findCategory(id);
        if (category.getStatus() == request.status()) {
            throw new ConflictException("Gallery category already has status " + request.status());
        }
        category.setStatus(request.status());
        category = categoryRepository.saveAndFlush(category);
        recordAudit(actorId, actorEmail, AuditAction.GALLERY_CATEGORY_STATUS_CHANGED, category,
                "Changed gallery category status to " + category.getStatus(), ipAddress);
        return mapper.toResponse(category, imageCounts(List.of(category)).get(category.getId()));
    }

    @Override
    @Transactional
    public void deleteCategory(Long id, Long actorId, String actorEmail, String ipAddress) {
        GalleryCategory category = categoryRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery category not found"));
        long imageCount = imageCounts(List.of(category)).getOrDefault(category.getId(), 0L);
        if (imageCount > 0) {
            throw new ConflictException(
                    "Gallery category cannot be deleted while images are assigned to it"
            );
        }

        recordAudit(actorId, actorEmail, AuditAction.GALLERY_CATEGORY_DELETED, category,
                "Deleted gallery category " + category.getName(), ipAddress);
        try {
            categoryRepository.delete(category);
            categoryRepository.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "Gallery category cannot be deleted while images are assigned to it"
            );
        }
    }

    private Map<Long, Long> imageCounts(List<GalleryCategory> categories) {
        return imageCountRepository.countImagesByCategory(
                categories.stream().map(GalleryCategory::getId).toList()
        );
    }

    private GalleryCategory findCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery category not found"));
    }

    private void ensureUnique(String name, String slug, Long excludedId) {
        boolean nameExists = excludedId == null
                ? categoryRepository.existsByNameIgnoreCase(name)
                : categoryRepository.existsByNameIgnoreCaseAndIdNot(name, excludedId);
        boolean slugExists = excludedId == null
                ? categoryRepository.existsBySlug(slug)
                : categoryRepository.existsBySlugAndIdNot(slug, excludedId);
        if (nameExists || slugExists) {
            throw new ConflictException("A gallery category with this name or slug already exists");
        }
        if (slug.isBlank()) {
            throw new BadRequestException("Category name cannot produce a valid URL slug");
        }
    }

    private GalleryCategory saveCategory(GalleryCategory category) {
        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("A gallery category with this name or slug already exists");
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("page must be non-negative and size must be between 1 and 100");
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void recordAudit(
            Long actorId,
            String actorEmail,
            AuditAction action,
            GalleryCategory category,
            String summary,
            String ipAddress
    ) {
        auditLogService.record(
                actorId,
                actorEmail,
                action,
                AuditTargetType.GALLERY_CATEGORY,
                category.getId().toString(),
                summary,
                Map.of("name", category.getName(), "status", category.getStatus().name()),
                ipAddress
        );
    }
}
