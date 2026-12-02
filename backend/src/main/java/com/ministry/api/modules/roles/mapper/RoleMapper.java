package com.ministry.api.modules.roles.mapper;

import com.ministry.api.modules.roles.Permission;
import com.ministry.api.modules.roles.Role;
import com.ministry.api.modules.roles.dto.PermissionResponse;
import com.ministry.api.modules.roles.dto.RoleDetailResponse;
import com.ministry.api.modules.roles.dto.RoleResponse;
import com.ministry.api.modules.roles.dto.RoleSummaryUserDto;
import com.ministry.api.modules.users.User;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Component
public class RoleMapper {

    public PermissionResponse toPermissionResponse(Permission permission) {
        return new PermissionResponse(
                permission.getId(),
                permission.getCode(),
                permission.getDescription()
        );
    }

    public RoleResponse toRoleResponse(Role role, long assignedUsersCount) {
        return new RoleResponse(
                role.getId(),
                role.getName(),
                role.getDescription(),
                role.isSystem(),
                assignedUsersCount,
                extractPermissionNames(role),
                role.getCreatedAt(),
                role.getUpdatedAt()
        );
    }

    public RoleDetailResponse toRoleDetailResponse(Role role, List<User> assignedUsers) {
        List<RoleSummaryUserDto> userDtos = assignedUsers.stream()
                .map(user -> new RoleSummaryUserDto(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getStatus()
                ))
                .toList();

        return new RoleDetailResponse(
                role.getId(),
                role.getName(),
                role.getDescription(),
                role.isSystem(),
                extractPermissionNames(role),
                userDtos,
                role.getCreatedAt(),
                role.getUpdatedAt()
        );
    }

    private Set<String> extractPermissionNames(Role role) {
        Set<String> permissions = new TreeSet<>();
        if (role.getPermissions() != null) {
            role.getPermissions().forEach(p -> permissions.add(p.getCode().name()));
        }
        return Collections.unmodifiableSet(permissions);
    }
}
