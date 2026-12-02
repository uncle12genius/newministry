package com.ministry.api.modules.users.dto;

import com.ministry.api.modules.users.AccountStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateUserStatusRequest(@NotNull AccountStatus status) {}
