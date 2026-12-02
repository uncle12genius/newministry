package com.ministry.api.modules.gallery.images.repository;

import com.ministry.api.modules.gallery.images.entity.GalleryImage;
import com.ministry.api.modules.gallery.categories.entity.GalleryCategoryStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GalleryImageRepository extends JpaRepository<GalleryImage, Long> {

    List<GalleryImage> findAllByCategoryIdOrderByDisplayOrderAscIdAsc(Long categoryId);

    long countByCategoryId(Long categoryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM GalleryImage i WHERE i.id = :id")
    Optional<GalleryImage> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT i FROM GalleryImage i
            JOIN FETCH i.category c
            WHERE i.id = :id AND c.status = :status
            """)
    Optional<GalleryImage> findPublicById(
            @Param("id") Long id,
            @Param("status") GalleryCategoryStatus status
    );
}
