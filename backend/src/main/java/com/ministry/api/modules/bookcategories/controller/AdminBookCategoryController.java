package com.ministry.api.modules.bookcategories.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.bookcategories.dto.BookCategoryResponse;
import com.ministry.api.modules.bookcategories.dto.CreateBookCategoryRequest;
import com.ministry.api.modules.bookcategories.dto.UpdateBookCategoryRequest;
import com.ministry.api.modules.bookcategories.dto.UpdateBookCategoryStatusRequest;
import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import com.ministry.api.modules.bookcategories.service.BookCategoryService;
import com.ministry.api.security.service.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${app.api.base-path}/admin/book-categories")
public class AdminBookCategoryController {

    private final BookCategoryService categoryService;

    public AdminBookCategoryController(BookCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('BOOK_CATEGORY_VIEW')")
    public ResponseEntity<ApiResponse<PageResponse<BookCategoryResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) BookCategoryStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.listAdminCategories(search, status, page, size), "Book categories retrieved"
        ));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('BOOK_CATEGORY_CREATE')")
    public ResponseEntity<ApiResponse<BookCategoryResponse>> create(
            @Valid @RequestBody CreateBookCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.createCategory(request, actor, servletRequest.getRemoteAddr()),
                "Book category created"
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('BOOK_CATEGORY_VIEW')")
    public ResponseEntity<ApiResponse<BookCategoryResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(categoryService.getCategory(id), "Book category retrieved"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('BOOK_CATEGORY_UPDATE')")
    public ResponseEntity<ApiResponse<BookCategoryResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBookCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.updateCategory(id, request, actor, servletRequest.getRemoteAddr()),
                "Book category updated"
        ));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('BOOK_CATEGORY_UPDATE')")
    public ResponseEntity<ApiResponse<BookCategoryResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBookCategoryStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.updateCategoryStatus(id, request, actor, servletRequest.getRemoteAddr()),
                "Book category status updated"
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('BOOK_CATEGORY_DELETE')")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        categoryService.deleteCategory(id, actor, servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.okMessage("Book category deleted"));
    }
}
