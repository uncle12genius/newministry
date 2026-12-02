package com.ministry.api.modules.roles.dto;

import com.ministry.api.modules.users.AccountStatus;

public record RoleSummaryUserDto(
        Long id,
        String fullName,
        String email,
        AccountStatus status
) {}
