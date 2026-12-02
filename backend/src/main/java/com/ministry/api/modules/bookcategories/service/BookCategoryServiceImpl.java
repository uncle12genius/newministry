package com.ministry.api.modules.bookcategories.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.common.util.SlugUtils;
import com.ministry.api.modules.bookcategories.dto.BookCategoryResponse;
import com.ministry.api.modules.bookcategories.dto.CreateBookCategoryRequest;
import com.ministry.api.modules.bookcategories.dto.UpdateBookCategoryRequest;
import com.ministry.api.modules.bookcategories.dto.UpdateBookCategoryStatusRequest;
import com.ministry.api.modules.bookcategories.entity.BookCategory;
import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import com.ministry.api.modules.bookcategories.mapper.BookCategoryMapper;
import com.ministry.api.modules.bookcategories.repository.BookCategoryBookCountRepository;
import com.ministry.api.modules.bookcategories.repository.BookCategoryRepository;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class BookCategoryServiceImpl implements BookCategoryService {

    private final BookCategoryRepository categoryRepository;
    private final BookCategoryBookCountRepository bookCountRepository;
    private final BookCategoryMapper mapper;
    private final AuditLogService auditLogService;

    public BookCategoryServiceImpl(
            BookCategoryRepository categoryRepository,
            BookCategoryBookCountRepository bookCountRepository,
            BookCategoryMapper mapper,
            AuditLogService auditLogService
    ) {
        this.categoryRepository = categoryRepository;
        this.bookCountRepository = bookCountRepository;
        this.mapper = mapper;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookCategoryResponse> listAdminCategories(
            String search, BookCategoryStatus status, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        Page<BookCategory> categories = categoryRepository.search(normalizedSearch, status, pageable);
        Map<Long, Long> counts = bookCountRepository.countBooksByCategory(
                categories.getContent().stream().map(BookCategory::getId).toList()
        );
        Page<BookCategoryResponse> responses = new PageImpl<>(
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
    public List<BookCategoryResponse> listPublicCategories() {
        List<BookCategory> categories = categoryRepository.findAllByStatusOrderByNameAsc(BookCategoryStatus.ACTIVE);
        Map<Long, Long> counts = bookCountRepository.countBooksByCategory(
                categories.stream().map(BookCategory::getId).toList()
        );
        return categories.stream().map(category -> mapper.toResponse(category, counts.get(category.getId()))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BookCategoryResponse getCategory(Long id) {
        return toResponse(findCategory(id));
    }

    @Override
    @Transactional
    public BookCategoryResponse createCategory(
            CreateBookCategoryRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        String name = request.name().trim();
        String slug = SlugUtils.toSlug(name);
        ensureUnique(name, slug, null);

        BookCategory category = new BookCategory();
        category.setName(name);
        category.setSlug(slug);
        category.setStatus(BookCategoryStatus.ACTIVE);
        category = categoryRepository.save(category);
        recordAudit(actor, AuditAction.BOOK_CATEGORY_CREATED, category, "Created book category " + name, ipAddress);
        return mapper.toResponse(category, null);
    }

    @Override
    @Transactional
    public BookCategoryResponse updateCategory(
            Long id, UpdateBookCategoryRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        BookCategory category = findCategory(id);
        String name = request.name().trim();
        String slug = SlugUtils.toSlug(name);
        ensureUnique(name, slug, id);

        category.setName(name);
        category.setSlug(slug);
        category = categoryRepository.save(category);
        recordAudit(actor, AuditAction.BOOK_CATEGORY_UPDATED, category, "Updated book category " + name, ipAddress);
        return toResponse(category);
    }

    @Override
    @Transactional
    public BookCategoryResponse updateCategoryStatus(
            Long id, UpdateBookCategoryStatusRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        BookCategory category = findCategory(id);
        category.setStatus(request.status());
        category = categoryRepository.save(category);
        recordAudit(
                actor,
                AuditAction.BOOK_CATEGORY_STATUS_CHANGED,
                category,
                "Changed book category status to " + category.getStatus(),
                ipAddress
        );
        return toResponse(category);
    }

    @Override
    @Transactional
    public void deleteCategory(Long id, AuthenticatedUser actor, String ipAddress) {
        BookCategory category = findCategory(id);
        long booksCount = bookCountRepository.countBooksByCategory(List.of(id)).getOrDefault(id, 0L);
        if (booksCount > 0) {
            throw new ConflictException(
                    "Category cannot be deleted while books are assigned to it; reassign those books first"
            );
        }

        String categoryName = category.getName();
        recordAudit(
                actor,
                AuditAction.BOOK_CATEGORY_DELETED,
                category,
                "Deleted book category " + categoryName,
                ipAddress
        );
        categoryRepository.delete(category);
    }

    private BookCategoryResponse toResponse(BookCategory category) {
        Map<Long, Long> counts = bookCountRepository.countBooksByCategory(List.of(category.getId()));
        return mapper.toResponse(category, counts.get(category.getId()));
    }

    private BookCategory findCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book category not found"));
    }

    private void ensureUnique(String name, String slug, Long excludedId) {
        boolean nameExists = excludedId == null
                ? categoryRepository.existsByNameIgnoreCase(name)
                : categoryRepository.existsByNameIgnoreCaseAndIdNot(name, excludedId);
        boolean slugExists = excludedId == null
                ? categoryRepository.existsBySlug(slug)
                : categoryRepository.existsBySlugAndIdNot(slug, excludedId);
        if (nameExists || slugExists) {
            throw new ConflictException("A book category with this name or slug already exists");
        }
        if (slug.isBlank()) {
            throw new ConflictException("Category name cannot produce a valid URL slug");
        }
    }

    private void recordAudit(
            AuthenticatedUser actor,
            AuditAction action,
            BookCategory category,
            String summary,
            String ipAddress
    ) {
        auditLogService.record(
                actor.getId(),
                actor.getUsername(),
                action,
                AuditTargetType.BOOK_CATEGORY,
                category.getId().toString(),
                summary,
                Map.of("name", category.getName(), "status", category.getStatus().name()),
                ipAddress
        );
    }
}
