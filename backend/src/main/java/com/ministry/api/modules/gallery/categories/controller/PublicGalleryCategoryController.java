package com.ministry.api.modules.gallery.categories.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.gallery.categories.dto.GalleryCategoryResponse;
import com.ministry.api.modules.gallery.categories.service.GalleryCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/gallery-categories")
@Tag(name = "Public Gallery Categories", description = "Active gallery categories")
public class PublicGalleryCategoryController {

    private final GalleryCategoryService categoryService;

    public PublicGalleryCategoryController(GalleryCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(summary = "List active gallery categories")
    public ResponseEntity<ApiResponse<List<GalleryCategoryResponse>>> list() {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.listPublicCategories(), "Active gallery categories retrieved"
        ));
    }
}
