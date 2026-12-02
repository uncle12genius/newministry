package com.ministry.api.modules.bookcategories.repository;

import com.ministry.api.modules.bookcategories.entity.BookCategory;
import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BookCategoryRepository extends JpaRepository<BookCategory, Long> {

    @Query(value = """
            SELECT c FROM BookCategory c
            WHERE (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.slug) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:status IS NULL OR c.status = :status)
            ORDER BY c.name ASC
            """,
            countQuery = """
            SELECT COUNT(c) FROM BookCategory c
            WHERE (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.slug) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:status IS NULL OR c.status = :status)
            """)
    Page<BookCategory> search(
            @Param("search") String search,
            @Param("status") BookCategoryStatus status,
            Pageable pageable
    );

    List<BookCategory> findAllByStatusOrderByNameAsc(BookCategoryStatus status);

    Optional<BookCategory> findById(Long id);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);
}
