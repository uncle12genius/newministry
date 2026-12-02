package com.ministry.api.modules.bookcategories.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.bookcategories.dto.BookCategoryResponse;
import com.ministry.api.modules.bookcategories.service.BookCategoryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/book-categories")
public class PublicBookCategoryController {

    private final BookCategoryService categoryService;

    public PublicBookCategoryController(BookCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<BookCategoryResponse>>> listActiveCategories() {
        return ResponseEntity.ok(ApiResponse.ok(
                categoryService.listPublicCategories(), "Active book categories retrieved"
        ));
    }
}
