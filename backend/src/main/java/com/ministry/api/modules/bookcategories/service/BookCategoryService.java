package com.ministry.api.modules.bookcategories.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.bookcategories.dto.BookCategoryResponse;
import com.ministry.api.modules.bookcategories.dto.CreateBookCategoryRequest;
import com.ministry.api.modules.bookcategories.dto.UpdateBookCategoryRequest;
import com.ministry.api.modules.bookcategories.dto.UpdateBookCategoryStatusRequest;
import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import com.ministry.api.security.service.AuthenticatedUser;

import java.util.List;

public interface BookCategoryService {

    PageResponse<BookCategoryResponse> listAdminCategories(
            String search, BookCategoryStatus status, int page, int size
    );

    List<BookCategoryResponse> listPublicCategories();

    BookCategoryResponse getCategory(Long id);

    BookCategoryResponse createCategory(
            CreateBookCategoryRequest request, AuthenticatedUser actor, String ipAddress
    );

    BookCategoryResponse updateCategory(
            Long id, UpdateBookCategoryRequest request, AuthenticatedUser actor, String ipAddress
    );

    BookCategoryResponse updateCategoryStatus(
            Long id, UpdateBookCategoryStatusRequest request, AuthenticatedUser actor, String ipAddress
    );

    void deleteCategory(Long id, AuthenticatedUser actor, String ipAddress);
}
