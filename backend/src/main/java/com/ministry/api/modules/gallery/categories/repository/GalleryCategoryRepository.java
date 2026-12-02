package com.ministry.api.modules.gallery.categories.repository;

import com.ministry.api.modules.gallery.categories.entity.GalleryCategory;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GalleryCategoryRepository extends JpaRepository<GalleryCategory, Long> {

    @Query(value = """
            SELECT c FROM GalleryCategory c
            WHERE (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.slug) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:status IS NULL OR c.status = :status)
            ORDER BY c.name ASC
            """,
            countQuery = """
            SELECT COUNT(c) FROM GalleryCategory c
            WHERE (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.slug) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:status IS NULL OR c.status = :status)
            """)
    Page<GalleryCategory> search(
            @Param("search") String search,
            @Param("status") GalleryCategoryStatus status,
            Pageable pageable
    );

    List<GalleryCategory> findAllByStatusOrderByNameAsc(GalleryCategoryStatus status);

    java.util.Optional<GalleryCategory> findBySlugAndStatus(String slug, GalleryCategoryStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM GalleryCategory c WHERE c.id = :id")
    java.util.Optional<GalleryCategory> findByIdForUpdate(@Param("id") Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);
}
