package com.ministry.api.modules.gallery.categories.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.gallery.categories.dto.GalleryCategoryResponse;
import com.ministry.api.modules.gallery.categories.dto.CreateGalleryCategoryRequest;
import com.ministry.api.modules.gallery.categories.dto.UpdateGalleryCategoryRequest;
import com.ministry.api.modules.gallery.categories.dto.UpdateGalleryCategoryStatusRequest;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;

import java.util.List;

public interface GalleryCategoryService {

    PageResponse<GalleryCategoryResponse> listAdminCategories(
            String search, GalleryCategoryStatus status, int page, int size
    );

    List<GalleryCategoryResponse> listPublicCategories();

    GalleryCategoryResponse getCategory(Long id);

    GalleryCategoryResponse createCategory(
            CreateGalleryCategoryRequest request, Long actorId, String actorEmail, String ipAddress
    );

    GalleryCategoryResponse updateCategory(
            Long id, UpdateGalleryCategoryRequest request, Long actorId, String actorEmail, String ipAddress
    );

    GalleryCategoryResponse updateCategoryStatus(
            Long id, UpdateGalleryCategoryStatusRequest request, Long actorId, String actorEmail, String ipAddress
    );

    void deleteCategory(Long id, Long actorId, String actorEmail, String ipAddress);
}
