package com.ministry.api.modules.roles.service;

import com.ministry.api.modules.roles.dto.CreateRoleRequest;
import com.ministry.api.modules.roles.dto.PermissionResponse;
import com.ministry.api.modules.roles.dto.RoleDetailResponse;
import com.ministry.api.modules.roles.dto.RoleResponse;
import com.ministry.api.modules.roles.dto.UpdateRoleRequest;
import com.ministry.api.security.service.AuthenticatedUser;

import java.util.List;

public interface RoleService {

    List<RoleResponse> listRoles();

    RoleDetailResponse getRoleById(Long roleId);

    RoleResponse createRole(CreateRoleRequest request, AuthenticatedUser actor, String clientIp);

    RoleResponse updateRole(Long roleId, UpdateRoleRequest request, AuthenticatedUser actor, String clientIp);

    void deleteRole(Long roleId, AuthenticatedUser actor, String clientIp);

    List<PermissionResponse> listPermissions();
}
