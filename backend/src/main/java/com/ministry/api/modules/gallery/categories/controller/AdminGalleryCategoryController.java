package com.ministry.api.modules.gallery.categories.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.gallery.categories.dto.CreateGalleryCategoryRequest;
import com.ministry.api.modules.gallery.categories.dto.GalleryCategoryResponse;
import com.ministry.api.modules.gallery.categories.dto.UpdateGalleryCategoryRequest;
import com.ministry.api.modules.gallery.categories.dto.UpdateGalleryCategoryStatusRequest;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;
import com.ministry.api.modules.gallery.categories.service.GalleryCategoryService;
import com.ministry.api.security.service.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@RequestMapping("${app.api.base-path}/admin/gallery-categories")
@Tag(name = "Admin Gallery Categories", description = "Gallery category administration")
public class AdminGalleryCategoryController {

    private final GalleryCategoryService categoryService;

    public AdminGalleryCategoryController(GalleryCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('GALLERY_VIEW')")
    @Operation(summary = "Search and paginate gallery categories")
    public ResponseEntity<ApiResponse<PageResponse<GalleryCategoryResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) GalleryCategoryStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.listAdminCategories(search, status, page, size),
                "Gallery categories retrieved"
        ));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('GALLERY_CREATE')")
    @Operation(summary = "Create an active gallery category")
    public ResponseEntity<ApiResponse<GalleryCategoryResponse>> create(
            @Valid @RequestBody CreateGalleryCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.createCategory(
                        request, actor.getId(), actor.getUsername(), servletRequest.getRemoteAddr()
                ),
                "Gallery category created"
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('GALLERY_VIEW')")
    public ResponseEntity<ApiResponse<GalleryCategoryResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.getCategory(id), "Gallery category retrieved"
        ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('GALLERY_UPDATE')")
    @Operation(summary = "Update a gallery category")
    public ResponseEntity<ApiResponse<GalleryCategoryResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateGalleryCategoryRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.updateCategory(
                        id, request, actor.getId(), actor.getUsername(), servletRequest.getRemoteAddr()
                ),
                "Gallery category updated"
        ));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('GALLERY_UPDATE')")
    @Operation(summary = "Activate or deactivate a gallery category")
    public ResponseEntity<ApiResponse<GalleryCategoryResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateGalleryCategoryStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.updateCategoryStatus(
                        id, request, actor.getId(), actor.getUsername(), servletRequest.getRemoteAddr()
                ),
                "Gallery category status updated"
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('GALLERY_DELETE')")
    @Operation(summary = "Delete a gallery category only when it has no images")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        categoryService.deleteCategory(
                id, actor.getId(), actor.getUsername(), servletRequest.getRemoteAddr()
        );
        return ResponseEntity.ok(ApiResponse.okMessage("Gallery category deleted"));
    }
}
