package com.ministry.api.modules.devotions.repository;

import com.ministry.api.modules.devotions.entity.Devotion;
import com.ministry.api.modules.devotions.entity.DevotionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

public interface DevotionRepository extends JpaRepository<Devotion, Long> {

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    @Query("""
            SELECT d FROM Devotion d
             WHERE (:search IS NULL OR LOWER(d.title) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(d.content) LIKE LOWER(CONCAT('%', :search, '%')))
               AND (:status IS NULL OR d.status = :status)
               AND (:fromDate IS NULL OR d.devotionDate >= :fromDate)
               AND (:toDate IS NULL OR d.devotionDate <= :toDate)
             ORDER BY d.devotionDate DESC, d.id DESC
            """)
    Page<Devotion> searchAdmin(
            @Param("search") String search,
            @Param("status") DevotionStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("""
            SELECT d FROM Devotion d
             WHERE d.status = :published
               AND d.publishedAt <= :now
               AND d.devotionDate <= :today
               AND (:fromDate IS NULL OR d.devotionDate >= :fromDate)
               AND (:toDate IS NULL OR d.devotionDate <= :toDate)
               AND (:search IS NULL OR LOWER(d.title) LIKE LOWER(CONCAT('%', :search, '%'))
                    OR LOWER(d.content) LIKE LOWER(CONCAT('%', :search, '%')))
             ORDER BY d.devotionDate DESC, d.publishedAt DESC, d.id DESC
            """)
    Page<Devotion> searchPublic(
            @Param("published") DevotionStatus published,
            @Param("now") Instant now,
            @Param("today") LocalDate today,
            @Param("search") String search,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable
    );

    @Query("""
            SELECT d FROM Devotion d
             WHERE d.slug = :slug
               AND d.status = :published
               AND d.publishedAt <= :now
               AND d.devotionDate <= :today
            """)
    Optional<Devotion> findPublicBySlug(
            @Param("slug") String slug,
            @Param("published") DevotionStatus published,
            @Param("now") Instant now,
            @Param("today") LocalDate today
    );

    @Query("""
            SELECT d FROM Devotion d
             WHERE d.status = :published
               AND d.publishedAt <= :now
               AND d.devotionDate <= :today
             ORDER BY d.devotionDate DESC, d.publishedAt DESC, d.id DESC
            """)
    Page<Devotion> findLatestPublic(
            @Param("published") DevotionStatus published,
            @Param("now") Instant now,
            @Param("today") LocalDate today,
            Pageable pageable
    );
}
