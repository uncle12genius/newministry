package com.ministry.api.modules.gallery.images.controller;

import com.ministry.api.modules.gallery.images.service.GalleryImageService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("${app.api.base-path}/gallery-images")
public class PublicGalleryImageDeliveryController {

    private static final Map<String, MediaType> IMAGE_MEDIA_TYPES = Map.of(
            "jpg", MediaType.IMAGE_JPEG,
            "jpeg", MediaType.IMAGE_JPEG,
            "png", MediaType.IMAGE_PNG,
            "webp", MediaType.parseMediaType("image/webp")
    );

    private final GalleryImageService imageService;

    public PublicGalleryImageDeliveryController(GalleryImageService imageService) {
        this.imageService = imageService;
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<Resource> get(@PathVariable Long id) {
        Resource image = imageService.getPublicImage(id);
        String filename = image.getFilename() == null ? "" : image.getFilename();
        int dot = filename.lastIndexOf('.');
        String extension = dot < 0 ? "" : filename.substring(dot + 1).toLowerCase();
        MediaType contentType = IMAGE_MEDIA_TYPES.getOrDefault(extension, MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(image);
    }
}
