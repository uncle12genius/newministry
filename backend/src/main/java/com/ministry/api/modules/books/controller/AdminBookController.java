package com.ministry.api.modules.books.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.books.dto.BookResponse;
import com.ministry.api.modules.books.dto.CreateBookRequest;
import com.ministry.api.modules.books.dto.UpdateBookRequest;
import com.ministry.api.modules.books.dto.UpdateBookStatusRequest;
import com.ministry.api.modules.books.dto.UpdateBookStockRequest;
import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.books.entity.BookStatus;
import com.ministry.api.modules.books.service.BookService;
import com.ministry.api.security.service.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("${app.api.base-path}/admin/books")
public class AdminBookController {

    private final BookService bookService;

    public AdminBookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('BOOK_VIEW')")
    public ResponseEntity<ApiResponse<PageResponse<BookResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BookFormat format,
            @RequestParam(required = false) BookStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookService.listAdminBooks(search, categoryId, format, status, page, size),
                "Books retrieved"
        ));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('BOOK_CREATE')")
    public ResponseEntity<ApiResponse<BookResponse>> create(
            @Valid @RequestPart("book") CreateBookRequest request,
            @RequestPart(value = "coverImage", required = false) MultipartFile cover,
            @RequestPart(value = "ebookFile", required = false) MultipartFile ebook,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookService.createBook(request, cover, ebook, actor, servletRequest.getRemoteAddr()),
                "Book created as draft"
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('BOOK_VIEW')")
    public ResponseEntity<ApiResponse<BookResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(bookService.getAdminBook(id), "Book retrieved"));
    }

    @PutMapping(path = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('BOOK_UPDATE')")
    public ResponseEntity<ApiResponse<BookResponse>> update(
            @PathVariable Long id,
            @Valid @RequestPart("book") UpdateBookRequest request,
            @RequestPart(value = "coverImage", required = false) MultipartFile cover,
            @RequestPart(value = "ebookFile", required = false) MultipartFile ebook,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookService.updateBook(id, request, cover, ebook, actor, servletRequest.getRemoteAddr()),
                "Book updated"
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('BOOK_DELETE')")
    public ResponseEntity<ApiResponse<Void>> archive(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        bookService.archiveBook(id, actor, servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.okMessage("Book archived"));
    }

    @PatchMapping("/{id}/stock")
    @PreAuthorize("hasAuthority('BOOK_UPDATE')")
    public ResponseEntity<ApiResponse<BookResponse>> updateStock(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBookStockRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookService.updateStock(id, request, actor, servletRequest.getRemoteAddr()),
                "Book stock updated"
        ));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAuthority('BOOK_UPDATE')")
    public ResponseEntity<ApiResponse<BookResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateBookStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookService.updateStatus(id, request, actor, servletRequest.getRemoteAddr()),
                "Book status updated"
        ));
    }
}
