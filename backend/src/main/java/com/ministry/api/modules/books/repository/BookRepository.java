package com.ministry.api.modules.books.repository;

import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import com.ministry.api.modules.books.entity.Book;
import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.books.entity.BookStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.Collection;
import java.util.List;

public interface BookRepository extends JpaRepository<Book, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Book b WHERE b.id IN :ids ORDER BY b.id")
    List<Book> findAllByIdForCheckout(@Param("ids") Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Book b WHERE b.id = :id")
    Optional<Book> findByIdForUpdate(@Param("id") Long id);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, Long id);

    @Query(value = """
            SELECT b FROM Book b JOIN FETCH b.category c
            WHERE (:search IS NULL OR LOWER(b.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.description) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:categoryId IS NULL OR c.id = :categoryId)
              AND (:format IS NULL OR b.format = :format)
              AND (:status IS NULL OR b.status = :status)
            ORDER BY b.createdAt DESC, b.id DESC
            """,
            countQuery = """
            SELECT COUNT(b) FROM Book b
            WHERE (:search IS NULL OR LOWER(b.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.description) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:categoryId IS NULL OR b.category.id = :categoryId)
              AND (:format IS NULL OR b.format = :format)
              AND (:status IS NULL OR b.status = :status)
            """)
    Page<Book> searchAdmin(
            @Param("search") String search,
            @Param("categoryId") Long categoryId,
            @Param("format") BookFormat format,
            @Param("status") BookStatus status,
            Pageable pageable
    );

    @Query(value = """
            SELECT b FROM Book b JOIN FETCH b.category c
            WHERE b.status = :status
              AND c.status = :categoryStatus
              AND (:search IS NULL OR LOWER(b.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.description) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:categoryId IS NULL OR c.id = :categoryId)
              AND (:format IS NULL OR b.format = :format)
            ORDER BY b.name ASC, b.id DESC
            """,
            countQuery = """
            SELECT COUNT(b) FROM Book b
            WHERE b.status = :status
              AND b.category.status = :categoryStatus
              AND (:search IS NULL OR LOWER(b.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(b.description) LIKE LOWER(CONCAT('%', :search, '%')))
              AND (:categoryId IS NULL OR b.category.id = :categoryId)
              AND (:format IS NULL OR b.format = :format)
            """)
    Page<Book> searchPublic(
            @Param("search") String search,
            @Param("categoryId") Long categoryId,
            @Param("format") BookFormat format,
            @Param("status") BookStatus status,
            @Param("categoryStatus") BookCategoryStatus categoryStatus,
            Pageable pageable
    );

    @Query("""
            SELECT b FROM Book b JOIN FETCH b.category c
            WHERE b.slug = :slug
              AND b.status = :status
              AND c.status = :categoryStatus
            """)
    Optional<Book> findPublishedBySlug(
            @Param("slug") String slug,
            @Param("status") BookStatus status,
            @Param("categoryStatus") BookCategoryStatus categoryStatus
    );
}
