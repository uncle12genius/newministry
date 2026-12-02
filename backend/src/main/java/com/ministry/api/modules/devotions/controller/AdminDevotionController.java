package com.ministry.api.modules.devotions.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.devotions.dto.CreateDevotionRequest;
import com.ministry.api.modules.devotions.dto.DevotionResponse;
import com.ministry.api.modules.devotions.dto.UpdateDevotionRequest;
import com.ministry.api.modules.devotions.dto.UpdateDevotionStatusRequest;
import com.ministry.api.modules.devotions.entity.DevotionStatus;
import com.ministry.api.modules.devotions.service.DevotionService;
import com.ministry.api.security.service.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;

@RestController
@RequestMapping("${app.api.base-path}/admin/devotions")
@Tag(name = "Admin Devotions", description = "Permission-protected daily devotion management")
public class AdminDevotionController {

    private final DevotionService devotionService;

    public AdminDevotionController(DevotionService devotionService) {
        this.devotionService = devotionService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('DEVOTION_VIEW')")
    @Operation(summary = "Search and filter devotions")
    public ResponseEntity<ApiResponse<PageResponse<DevotionResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) DevotionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                devotionService.listAdmin(search, status, fromDate, toDate, page, size),
                "Devotions retrieved"
        ));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('DEVOTION_CREATE')")
    @Operation(summary = "Create a devotion in draft status")
    public ResponseEntity<ApiResponse<DevotionResponse>> create(
            @Valid @RequestBody CreateDevotionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                devotionService.create(request, actor, servletRequest.getRemoteAddr()),
                "Devotion created as draft"
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('DEVOTION_VIEW')")
    public ResponseEntity<ApiResponse<DevotionResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(devotionService.getAdmin(id), "Devotion retrieved"));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('DEVOTION_UPDATE')")
    @Operation(summary = "Update an existing non-archived devotion")
    public ResponseEntity<ApiResponse<DevotionResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDevotionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                devotionService.update(id, request, actor, servletRequest.getRemoteAddr()),
                "Devotion updated"
        ));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("""
            hasAuthority('DEVOTION_PUBLISH') or
            hasAuthority('DEVOTION_DELETE') or
            hasAuthority('DEVOTION_UPDATE')
            """)
    @Operation(summary = "Publish, unpublish, archive, or restore a devotion")
    public ResponseEntity<ApiResponse<DevotionResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDevotionStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                devotionService.updateStatus(id, request, actor, servletRequest.getRemoteAddr()),
                "Devotion status updated"
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('DEVOTION_DELETE')")
    @Operation(summary = "Permanently delete an archived devotion")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        devotionService.delete(id, actor, servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.okMessage("Devotion deleted"));
    }
}
