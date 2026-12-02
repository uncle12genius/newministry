package com.ministry.api.modules.gallery.images.service;

import com.ministry.api.modules.gallery.images.dto.GalleryImageMetadataRequest;
import com.ministry.api.modules.gallery.images.dto.GalleryImageResponse;
import com.ministry.api.modules.gallery.images.dto.ReorderGalleryImagesRequest;
import com.ministry.api.modules.gallery.images.dto.UploadGalleryImagesRequest;
import com.ministry.api.modules.gallery.images.dto.UpdateGalleryImageRequest;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface GalleryImageService {

    List<GalleryImageResponse> listAdminImages(Long categoryId);

    List<GalleryImageResponse> upload(
            Long categoryId,
            UploadGalleryImagesRequest request,
            List<MultipartFile> files,
            Long actorId,
            String actorEmail,
            String ipAddress
    );

    GalleryImageResponse update(
            Long imageId,
            UpdateGalleryImageRequest request,
            MultipartFile replacement,
            Long actorId,
            String actorEmail,
            String ipAddress
    );

    void delete(Long imageId, Long actorId, String actorEmail, String ipAddress);

    List<GalleryImageResponse> reorder(
            Long categoryId,
            ReorderGalleryImagesRequest request,
            Long actorId,
            String actorEmail,
            String ipAddress
    );

    List<GalleryImageResponse> listPublicImages(String categorySlug);

    Resource getPublicImage(Long imageId);
}
