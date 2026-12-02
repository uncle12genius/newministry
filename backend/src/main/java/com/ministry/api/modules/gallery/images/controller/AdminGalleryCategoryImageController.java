package com.ministry.api.modules.gallery.images.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.gallery.images.dto.GalleryImageResponse;
import com.ministry.api.modules.gallery.images.dto.ReorderGalleryImagesRequest;
import com.ministry.api.modules.gallery.images.dto.UploadGalleryImagesRequest;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/admin/gallery-categories/{id}/images")
@Tag(name = "Admin Gallery Images", description = "Gallery image upload and ordering")
public class AdminGalleryCategoryImageController {

    private final GalleryImageService imageService;

    public AdminGalleryCategoryImageController(GalleryImageService imageService) {
        this.imageService = imageService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('GALLERY_VIEW')")
    @Operation(summary = "List images in a gallery category")
    public ResponseEntity<ApiResponse<List<GalleryImageResponse>>> list(@PathVariable("id") Long categoryId) {
        return ResponseEntity.ok(ApiResponse.ok(
                imageService.listAdminImages(categoryId), "Gallery images retrieved"
        ));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('GALLERY_CREATE')")
    @Operation(summary = "Upload one or more images to a gallery category")
    public ResponseEntity<ApiResponse<List<GalleryImageResponse>>> upload(
            @PathVariable("id") Long categoryId,
            @Valid @RequestPart("metadata") UploadGalleryImagesRequest request,
            @RequestPart("files") List<MultipartFile> files,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                imageService.upload(
                        categoryId, request, files, actor.getId(), actor.getUsername(),
                        servletRequest.getRemoteAddr()
                ),
                "Gallery images uploaded"
        ));
    }

    @PutMapping("/reorder")
    @PreAuthorize("hasAuthority('GALLERY_UPDATE')")
    @Operation(summary = "Set the display order for every image in a category")
    public ResponseEntity<ApiResponse<List<GalleryImageResponse>>> reorder(
            @PathVariable("id") Long categoryId,
            @Valid @RequestBody ReorderGalleryImagesRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                imageService.reorder(
                        categoryId, request, actor.getId(), actor.getUsername(), servletRequest.getRemoteAddr()
                ),
                "Gallery image order updated"
        ));
    }
}
