package com.ministry.api.modules.books.dto;

import com.ministry.api.modules.books.entity.BookStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateBookStatusRequest(@NotNull BookStatus status) {}
