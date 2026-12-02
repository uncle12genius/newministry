package com.ministry.api.modules.gallery.images.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategory;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;
import com.ministry.api.modules.gallery.categories.repository.GalleryCategoryRepository;
import com.ministry.api.modules.gallery.images.dto.GalleryImageResponse;
import com.ministry.api.modules.gallery.images.dto.ReorderGalleryImagesRequest;
import com.ministry.api.modules.gallery.images.dto.UploadGalleryImagesRequest;
import com.ministry.api.modules.gallery.images.dto.UpdateGalleryImageRequest;
import com.ministry.api.modules.gallery.images.entity.GalleryImage;
import com.ministry.api.modules.gallery.images.mapper.GalleryImageMapper;
import com.ministry.api.modules.gallery.images.repository.GalleryImageRepository;
import com.ministry.api.modules.storage.FileStorageService;
import com.ministry.api.modules.storage.StoredFileDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class GalleryImageServiceImpl implements GalleryImageService {

    private static final Logger log = LoggerFactory.getLogger(GalleryImageServiceImpl.class);
    private static final int MAX_IMAGES_PER_CATEGORY = 10;

    private final GalleryCategoryRepository categoryRepository;
    private final GalleryImageRepository imageRepository;
    private final FileStorageService fileStorageService;
    private final GalleryImageUploadValidator uploadValidator;
    private final GalleryImageMapper mapper;
    private final AuditLogService auditLogService;
    private final String publicApiBaseUrl;
    private final String apiBasePath;

    public GalleryImageServiceImpl(
            GalleryCategoryRepository categoryRepository,
            GalleryImageRepository imageRepository,
            FileStorageService fileStorageService,
            GalleryImageUploadValidator uploadValidator,
            GalleryImageMapper mapper,
            AuditLogService auditLogService,
            AppProperties appProperties
    ) {
        this.categoryRepository = categoryRepository;
        this.imageRepository = imageRepository;
        this.fileStorageService = fileStorageService;
        this.uploadValidator = uploadValidator;
        this.mapper = mapper;
        this.auditLogService = auditLogService;
        this.publicApiBaseUrl = appProperties.emailDelivery().publicApiBaseUrl();
        this.apiBasePath = appProperties.api().basePath();
    }

    @Override
    @Transactional(readOnly = true)
    public List<GalleryImageResponse> listAdminImages(Long categoryId) {
        findCategory(categoryId);
        return imageRepository.findAllByCategoryIdOrderByDisplayOrderAscIdAsc(categoryId)
                .stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public List<GalleryImageResponse> upload(
            Long categoryId,
            UploadGalleryImagesRequest request,
            List<MultipartFile> files,
            Long actorId,
            String actorEmail,
            String ipAddress
    ) {
        GalleryCategory category = lockCategory(categoryId);
        validateUploadBatch(request, files);
        List<String> originalFilenames = files.stream()
                .map(uploadValidator::validateAndGetOriginalFilename)
                .toList();

        long existingCount = imageRepository.countByCategoryId(categoryId);
        if (existingCount + files.size() > MAX_IMAGES_PER_CATEGORY) {
            throw new ConflictException("A gallery category may contain at most 10 images");
        }

        int nextOrder = imageRepository.findAllByCategoryIdOrderByDisplayOrderAscIdAsc(categoryId)
                .stream().mapToInt(GalleryImage::getDisplayOrder).max().orElse(-1) + 1;
        List<GalleryImage> savedImages = new ArrayList<>();

        for (int index = 0; index < files.size(); index++) {
            StoredFileDto storedFile = fileStorageService.store(files.get(index), "gallery/images");
            cleanupIfTransactionRollsBack(storedFile.storageKey());

            GalleryImage image = new GalleryImage();
            image.setCategory(category);
            image.setStoragePath(storedFile.storageKey());
            image.setOriginalFilename(originalFilenames.get(index));
            image.setAltText(request.images().get(index).altText().trim());
            image.setCaption(normalize(request.images().get(index).caption()));
            image.setDisplayOrder(nextOrder + index);
            image.setUploadedBy(actorEmail);
            image = imageRepository.saveAndFlush(image);
            recordAudit(actorId, actorEmail, AuditAction.GALLERY_IMAGE_CREATED, image,
                    "Uploaded gallery image " + image.getId(), ipAddress);
            savedImages.add(image);
        }
        return savedImages.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public GalleryImageResponse update(
            Long imageId,
            UpdateGalleryImageRequest request,
            MultipartFile replacement,
            Long actorId,
            String actorEmail,
            String ipAddress
    ) {
        Long categoryId = findImage(imageId).getCategory().getId();
        lockCategory(categoryId);
        GalleryImage image = lockImage(imageId);
        String oldStoragePath = image.getStoragePath();
        boolean replaced = replacement != null && !replacement.isEmpty();

        if (replaced) {
            String originalFilename = uploadValidator.validateAndGetOriginalFilename(replacement);
            StoredFileDto storedFile = fileStorageService.store(replacement, "gallery/images");
            cleanupIfTransactionRollsBack(storedFile.storageKey());
            image.setStoragePath(storedFile.storageKey());
            image.setOriginalFilename(originalFilename);
        }
        image.setAltText(request.altText().trim());
        image.setCaption(normalize(request.caption()));
        image = imageRepository.saveAndFlush(image);

        if (replaced) {
            deleteAfterCommit(oldStoragePath);
        }
        recordAudit(actorId, actorEmail,
                replaced ? AuditAction.GALLERY_IMAGE_REPLACED : AuditAction.GALLERY_IMAGE_UPDATED,
                image,
                replaced ? "Replaced gallery image " + image.getId() : "Updated gallery image metadata",
                ipAddress);
        return toResponse(image);
    }

    @Override
    @Transactional
    public void delete(Long imageId, Long actorId, String actorEmail, String ipAddress) {
        Long categoryId = findImage(imageId).getCategory().getId();
        lockCategory(categoryId);
        GalleryImage image = lockImage(imageId);
        String storagePath = image.getStoragePath();
        recordAudit(actorId, actorEmail, AuditAction.GALLERY_IMAGE_DELETED, image,
                "Deleted gallery image " + image.getId(), ipAddress);
        imageRepository.delete(image);
        imageRepository.flush();
        deleteAfterCommit(storagePath);
    }

    @Override
    @Transactional
    public List<GalleryImageResponse> reorder(
            Long categoryId,
            ReorderGalleryImagesRequest request,
            Long actorId,
            String actorEmail,
            String ipAddress
    ) {
        lockCategory(categoryId);
        List<GalleryImage> images = imageRepository.findAllByCategoryIdOrderByDisplayOrderAscIdAsc(categoryId);
        List<Long> requestedIds = request.imageIds();
        Set<Long> uniqueIds = new HashSet<>(requestedIds);
        Set<Long> existingIds = images.stream().map(GalleryImage::getId).collect(java.util.stream.Collectors.toSet());
        if (uniqueIds.size() != requestedIds.size() || !uniqueIds.equals(existingIds)) {
            throw new BadRequestException("imageIds must contain every image in this category exactly once");
        }

        Map<Long, GalleryImage> byId = images.stream()
                .collect(java.util.stream.Collectors.toMap(GalleryImage::getId, image -> image));
        List<GalleryImage> reordered = new ArrayList<>(requestedIds.size());
        for (int index = 0; index < requestedIds.size(); index++) {
            GalleryImage image = byId.get(requestedIds.get(index));
            image.setDisplayOrder(index);
            reordered.add(image);
        }
        imageRepository.saveAllAndFlush(reordered);
        auditLogService.record(
                actorId,
                actorEmail,
                AuditAction.GALLERY_IMAGES_REORDERED,
                AuditTargetType.GALLERY_CATEGORY,
                categoryId.toString(),
                "Reordered gallery category images",
                Map.of("imageIds", requestedIds),
                ipAddress
        );
        return reordered.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<GalleryImageResponse> listPublicImages(String categorySlug) {
        GalleryCategory category = categoryRepository.findBySlugAndStatus(
                        categorySlug, GalleryCategoryStatus.ACTIVE
                )
                .orElseThrow(() -> new ResourceNotFoundException("Active gallery category not found"));
        return imageRepository.findAllByCategoryIdOrderByDisplayOrderAscIdAsc(category.getId())
                .stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Resource getPublicImage(Long imageId) {
        GalleryImage image = imageRepository.findPublicById(imageId, GalleryCategoryStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery image not found"));
        return fileStorageService.loadAsResource(image.getStoragePath());
    }

    private void validateUploadBatch(UploadGalleryImagesRequest request, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new BadRequestException("At least one image file is required");
        }
        if (request.images().size() != files.size()) {
            throw new BadRequestException("Provide exactly one image metadata entry for each uploaded file");
        }
    }

    private GalleryCategory findCategory(Long categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery category not found"));
    }

    private GalleryCategory lockCategory(Long categoryId) {
        return categoryRepository.findByIdForUpdate(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery category not found"));
    }

    private GalleryImage lockImage(Long imageId) {
        return imageRepository.findByIdForUpdate(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery image not found"));
    }

    private GalleryImage findImage(Long imageId) {
        return imageRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Gallery image not found"));
    }

    private GalleryImageResponse toResponse(GalleryImage image) {
        String baseUrl = publicApiBaseUrl.replaceAll("/+$", "");
        return mapper.toResponse(
                image,
                baseUrl + apiBasePath + "/gallery-images/" + image.getId() + "/file"
        );
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void recordAudit(
            Long actorId,
            String actorEmail,
            AuditAction action,
            GalleryImage image,
            String summary,
            String ipAddress
    ) {
        auditLogService.record(
                actorId,
                actorEmail,
                action,
                AuditTargetType.GALLERY_IMAGE,
                image.getId().toString(),
                summary,
                Map.of(
                        "categoryId", image.getCategory().getId(),
                        "displayOrder", image.getDisplayOrder()
                ),
                ipAddress
        );
    }

    private void cleanupIfTransactionRollsBack(String storagePath) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteFileSafely(storagePath);
                }
            }
        });
    }

    private void deleteAfterCommit(String storagePath) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteFileSafely(storagePath);
            }
        });
    }

    private void deleteFileSafely(String storagePath) {
        try {
            fileStorageService.delete(storagePath);
        } catch (RuntimeException exception) {
            log.error("Failed to clean up gallery image storage object", exception);
        }
    }
}
