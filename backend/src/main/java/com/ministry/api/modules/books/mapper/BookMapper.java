package com.ministry.api.modules.books.mapper;

import com.ministry.api.modules.books.dto.BookResponse;
import com.ministry.api.modules.books.entity.Book;
import org.springframework.stereotype.Component;

@Component
public class BookMapper {

    public BookResponse toResponse(Book book, String coverImageUrl) {
        return new BookResponse(
                book.getId(),
                book.getName(),
                book.getSlug(),
                book.getDescription(),
                book.getCategory().getId(),
                book.getCategory().getName(),
                coverImageUrl,
                book.getFormat(),
                book.getPrice(),
                book.getAvailableQuantity(),
                book.getEbookFilePath() != null,
                book.getStatus(),
                book.getCreatedBy(),
                book.getCreatedAt(),
                book.getUpdatedAt()
        );
    }
}
