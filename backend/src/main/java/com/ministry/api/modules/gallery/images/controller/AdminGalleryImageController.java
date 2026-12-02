package com.ministry.api.modules.gallery.images.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.gallery.images.dto.GalleryImageResponse;
import com.ministry.api.modules.gallery.images.dto.UpdateGalleryImageRequest;
import com.ministry.api.modules.gallery.images.service.GalleryImageService;
import com.ministry.api.security.service.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("${app.api.base-path}/admin/gallery-images")
@Tag(name = "Admin Gallery Image", description = "Gallery image metadata, replacement, and deletion")
public class AdminGalleryImageController {

    private final GalleryImageService imageService;

    public AdminGalleryImageController(GalleryImageService imageService) {
        this.imageService = imageService;
    }

    @PatchMapping(path = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('GALLERY_UPDATE')")
    @Operation(summary = "Update image text or replace the image file")
    public ResponseEntity<ApiResponse<GalleryImageResponse>> update(
            @PathVariable Long id,
            @Valid @RequestPart("metadata") UpdateGalleryImageRequest request,
            @RequestPart(value = "image", required = false) MultipartFile replacement,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                imageService.update(
                        id, request, replacement, actor.getId(), actor.getUsername(), servletRequest.getRemoteAddr()
                ),
                "Gallery image updated"
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('GALLERY_DELETE')")
    @Operation(summary = "Delete a gallery image")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        imageService.delete(id, actor.getId(), actor.getUsername(), servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.okMessage("Gallery image deleted"));
    }
}
