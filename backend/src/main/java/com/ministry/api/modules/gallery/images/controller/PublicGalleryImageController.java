package com.ministry.api.modules.gallery.images.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.gallery.images.dto.GalleryImageResponse;
import com.ministry.api.modules.gallery.images.service.GalleryImageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/gallery-categories")
@Tag(name = "Public Gallery Images", description = "Images belonging to active gallery categories")
public class PublicGalleryImageController {

    private final GalleryImageService imageService;

    public PublicGalleryImageController(GalleryImageService imageService) {
        this.imageService = imageService;
    }

    @GetMapping("/{slug}/images")
    @Operation(summary = "List images for an active category")
    public ResponseEntity<ApiResponse<List<GalleryImageResponse>>> list(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(
                imageService.listPublicImages(slug), "Gallery images retrieved"
        ));
    }
}
