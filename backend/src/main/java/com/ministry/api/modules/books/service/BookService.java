package com.ministry.api.modules.books.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.books.dto.BookResponse;
import com.ministry.api.modules.books.dto.CreateBookRequest;
import com.ministry.api.modules.books.dto.UpdateBookRequest;
import com.ministry.api.modules.books.dto.UpdateBookStatusRequest;
import com.ministry.api.modules.books.dto.UpdateBookStockRequest;
import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.books.entity.BookStatus;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.web.multipart.MultipartFile;

public interface BookService {

    PageResponse<BookResponse> listAdminBooks(
            String search, Long categoryId, BookFormat format, BookStatus status, int page, int size
    );

    PageResponse<BookResponse> listPublicBooks(
            String search, Long categoryId, BookFormat format, int page, int size
    );

    BookResponse getAdminBook(Long id);
    BookResponse getPublicBook(String slug);

    BookResponse createBook(
            CreateBookRequest request, MultipartFile cover, MultipartFile ebook,
            AuthenticatedUser actor, String ipAddress
    );

    BookResponse updateBook(
            Long id, UpdateBookRequest request, MultipartFile cover, MultipartFile ebook,
            AuthenticatedUser actor, String ipAddress
    );

    BookResponse updateStock(
            Long id, UpdateBookStockRequest request, AuthenticatedUser actor, String ipAddress
    );

    BookResponse updateStatus(
            Long id, UpdateBookStatusRequest request, AuthenticatedUser actor, String ipAddress
    );

    void archiveBook(Long id, AuthenticatedUser actor, String ipAddress);

    String getPublishedCoverStorageKey(String slug);
}
