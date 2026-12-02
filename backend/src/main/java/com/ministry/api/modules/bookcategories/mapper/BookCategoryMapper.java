package com.ministry.api.modules.bookcategories.mapper;

import com.ministry.api.modules.bookcategories.dto.BookCategoryResponse;
import com.ministry.api.modules.bookcategories.entity.BookCategory;
import org.springframework.stereotype.Component;

@Component
public class BookCategoryMapper {

    public BookCategoryResponse toResponse(BookCategory category, Long booksCount) {
        return new BookCategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getStatus(),
                booksCount,
                booksCount != null,
                category.getCreatedBy(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }
}
