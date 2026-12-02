package com.ministry.api.modules.users.service;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.dto.AdminUserResponse;
import com.ministry.api.modules.users.dto.UpdateUserRequest;
import com.ministry.api.modules.users.dto.UpdateUserRolesRequest;
import com.ministry.api.modules.users.dto.UpdateUserStatusRequest;

public interface UserManagementService {

    PageResponse<AdminUserResponse> listUsers(String search, Long roleId, AccountStatus status, int page, int size);

    AdminUserResponse getUser(Long userId);

    AdminUserResponse updateUser(Long userId, UpdateUserRequest request, String clientIp);

    AdminUserResponse updateUserRoles(Long userId, UpdateUserRolesRequest request, String clientIp);

    AdminUserResponse updateUserStatus(Long userId, UpdateUserStatusRequest request, String clientIp);

    void deleteUser(Long userId, String clientIp);
}
