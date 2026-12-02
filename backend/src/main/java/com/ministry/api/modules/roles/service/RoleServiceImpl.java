package com.ministry.api.modules.roles.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.modules.roles.Permission;
import com.ministry.api.modules.roles.PermissionCode;
import com.ministry.api.modules.roles.PermissionRepository;
import com.ministry.api.modules.roles.Role;
import com.ministry.api.modules.roles.RoleRepository;
import com.ministry.api.modules.roles.SystemRole;
import com.ministry.api.modules.roles.dto.CreateRoleRequest;
import com.ministry.api.modules.roles.dto.PermissionResponse;
import com.ministry.api.modules.roles.dto.RoleDetailResponse;
import com.ministry.api.modules.roles.dto.RoleResponse;
import com.ministry.api.modules.roles.dto.UpdateRoleRequest;
import com.ministry.api.modules.roles.mapper.RoleMapper;
import com.ministry.api.modules.invitations.repository.UserInvitationRepository;
import com.ministry.api.modules.users.User;
import com.ministry.api.modules.users.UserRepository;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRepository userRepository;
    private final RoleMapper roleMapper;
    private final AuditLogService auditLogService;
    private final UserInvitationRepository invitationRepository;

    public RoleServiceImpl(
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            UserRepository userRepository,
            RoleMapper roleMapper,
            AuditLogService auditLogService,
            UserInvitationRepository invitationRepository
    ) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRepository = userRepository;
        this.roleMapper = roleMapper;
        this.auditLogService = auditLogService;
        this.invitationRepository = invitationRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<RoleResponse> listRoles() {
        return roleRepository.findAllByOrderBySystemDescNameAsc().stream()
                .map(role -> roleMapper.toRoleResponse(role, userRepository.countUsersByRoleId(role.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RoleDetailResponse getRoleById(Long roleId) {
        Role role = findRole(roleId);
        return roleMapper.toRoleDetailResponse(role, userRepository.findUsersByRoleId(roleId));
    }

    @Override
    @Transactional
    public RoleResponse createRole(CreateRoleRequest request, AuthenticatedUser actor, String clientIp) {
        String normalizedName = normalizeRoleName(request.name());
        if (SystemRole.DEFAULT_SYSTEM_ROLES.contains(normalizedName)) {
            throw new ConflictException("The requested role name is reserved for a system role");
        }
        if (roleRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ConflictException("A role with this name already exists");
        }
        Set<Permission> permissions = resolvePermissions(request.permissions());
        rejectAdministrativePermissions(permissions);

        Role role = new Role();
        role.setName(normalizedName);
        role.setDescription(normalizeDescription(request.description()));
        role.setSystem(false);
        role.setPermissions(permissions);
        Role saved = roleRepository.save(role);
        audit(actor, AuditAction.ROLE_CREATED, saved, "Created custom role", clientIp,
                Map.of("name", normalizedName, "permissions", request.permissions()));
        return roleMapper.toRoleResponse(saved, 0);
    }

    @Override
    @Transactional
    public RoleResponse updateRole(
            Long roleId, UpdateRoleRequest request, AuthenticatedUser actor, String clientIp
    ) {
        Role role = findRole(roleId);
        if (role.isSystem()) {
            throw new ConflictException("System roles cannot be modified");
        }
        String normalizedName = normalizeRoleName(request.name());
        if (SystemRole.DEFAULT_SYSTEM_ROLES.contains(normalizedName)) {
            throw new ConflictException("The requested role name is reserved for a system role");
        }
        if (roleRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, roleId)) {
            throw new ConflictException("A role with this name already exists");
        }
        Set<Permission> permissions = resolvePermissions(request.permissions());
        rejectAdministrativePermissions(permissions);

        String oldName = role.getName();
        role.setName(normalizedName);
        role.setDescription(normalizeDescription(request.description()));
        role.setPermissions(permissions);
        Role saved = roleRepository.save(role);
        invalidateAssignedUsers(roleId);
        audit(actor, AuditAction.ROLE_UPDATED, saved, "Updated custom role", clientIp,
                Map.of("previousName", oldName, "name", normalizedName, "permissions", request.permissions()));
        return roleMapper.toRoleResponse(saved, userRepository.countUsersByRoleId(roleId));
    }

    @Override
    @Transactional
    public void deleteRole(Long roleId, AuthenticatedUser actor, String clientIp) {
        Role role = findRole(roleId);
        if (role.isSystem() || SystemRole.DEFAULT_SYSTEM_ROLES.contains(role.getName())) {
            throw new ConflictException("System roles cannot be deleted");
        }
        long assignedUsers = userRepository.countUsersByRoleId(roleId);
        if (assignedUsers > 0) {
            throw new ConflictException("Role is assigned to users and cannot be deleted");
        }
        if (invitationRepository.countByAssignedRoleId(roleId) > 0) {
            throw new ConflictException("Role is assigned to invitations and cannot be deleted");
        }
        audit(actor, AuditAction.ROLE_DELETED, role, "Deleted custom role", clientIp,
                Map.of("name", role.getName()));
        roleRepository.delete(role);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<PermissionResponse> listPermissions() {
        return permissionRepository.findAllByOrderByCodeAsc().stream()
                .map(roleMapper::toPermissionResponse)
                .toList();
    }

    private Role findRole(Long roleId) {
        return roleRepository.findWithPermissionsById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found"));
    }

    private Set<Permission> resolvePermissions(Set<PermissionCode> permissionCodes) {
        if (permissionCodes == null || permissionCodes.isEmpty()) {
            throw new BadRequestException("At least one permission must be selected");
        }
        Set<Permission> permissions = new HashSet<>(permissionRepository.findByCodeIn(permissionCodes));
        if (permissions.size() != permissionCodes.size()) {
            throw new BadRequestException("One or more permissions are not recognized");
        }
        return permissions;
    }

    private void rejectAdministrativePermissions(Set<Permission> permissions) {
        Set<PermissionCode> reserved = EnumSet.copyOf(SystemRole.SUPER_ADMIN_ONLY_PERMISSIONS);
        boolean containsReserved = permissions.stream().anyMatch(permission -> reserved.contains(permission.getCode()));
        if (containsReserved) {
            throw new BadRequestException("Administrative user, invitation, and role permissions are reserved for SUPER_ADMIN");
        }
    }

    private String normalizeRoleName(String name) {
        return name.trim().replaceAll("\\s+", "_").toUpperCase(Locale.ROOT);
    }

    private String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }

    private void invalidateAssignedUsers(Long roleId) {
        userRepository.incrementTokenVersionForRole(roleId);
    }

    private void audit(
            AuthenticatedUser actor,
            AuditAction action,
            Role target,
            String summary,
            String clientIp,
            Map<String, Object> details
    ) {
        auditLogService.record(
                actor == null ? null : actor.getId(),
                actor == null ? "SYSTEM" : actor.getUsername(),
                action,
                AuditTargetType.ROLE,
                String.valueOf(target.getId()),
                summary,
                details,
                clientIp
        );
    }
}
