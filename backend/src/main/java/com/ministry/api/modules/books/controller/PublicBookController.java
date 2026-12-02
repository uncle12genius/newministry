package com.ministry.api.modules.books.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.books.dto.BookResponse;
import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.books.service.BookService;
import com.ministry.api.modules.storage.FileStorageService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("${app.api.base-path}/books")
public class PublicBookController {

    private final BookService bookService;
    private final FileStorageService fileStorageService;

    public PublicBookController(BookService bookService, FileStorageService fileStorageService) {
        this.bookService = bookService;
        this.fileStorageService = fileStorageService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<BookResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BookFormat format,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookService.listPublicBooks(search, categoryId, format, page, size),
                "Published books retrieved"
        ));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<ApiResponse<BookResponse>> get(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(bookService.getPublicBook(slug), "Published book retrieved"));
    }

    @GetMapping("/{slug}/cover")
    public ResponseEntity<Resource> cover(@PathVariable String slug) {
        Resource resource = fileStorageService.loadAsResource(bookService.getPublishedCoverStorageKey(slug));
        MediaType contentType = MediaTypeFactory.getMediaType(resource)
                .filter(type -> type.getType().equals("image"))
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(contentType)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .body(resource);
    }
}
