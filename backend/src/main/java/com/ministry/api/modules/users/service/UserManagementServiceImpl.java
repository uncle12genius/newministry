package com.ministry.api.modules.users.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.modules.roles.Role;
import com.ministry.api.modules.roles.RoleRepository;
import com.ministry.api.modules.roles.SystemRole;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.User;
import com.ministry.api.modules.users.UserRepository;
import com.ministry.api.modules.users.dto.AdminUserResponse;
import com.ministry.api.modules.users.dto.UpdateUserRequest;
import com.ministry.api.modules.users.dto.UpdateUserRolesRequest;
import com.ministry.api.modules.users.dto.UpdateUserStatusRequest;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class UserManagementServiceImpl implements UserManagementService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuditLogService auditLogService;

    public UserManagementServiceImpl(
            UserRepository userRepository,
            RoleRepository roleRepository,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> listUsers(
            String search, Long roleId, AccountStatus status, int page, int size
    ) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.max(1, Math.min(size, 100));
        String normalizedSearch = search == null || search.isBlank() ? null : search.trim();
        return PageResponse.from(userRepository.searchUsers(
                normalizedSearch, roleId, status, PageRequest.of(boundedPage, boundedSize)
        ).map(this::toResponse));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminUserResponse getUser(Long userId) {
        return toResponse(findUser(userId));
    }

    @Override
    @Transactional
    public AdminUserResponse updateUser(Long userId, UpdateUserRequest request, String clientIp) {
        User user = findUser(userId);
        if (user.getStatus() == AccountStatus.INVITED) {
            throw new ConflictException("Invited user details must be changed through the invitation workflow");
        }
        String email = normalizeEmail(request.email());
        if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account already exists for this email address");
        }

        boolean emailChanged = !email.equalsIgnoreCase(user.getEmail());
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        if (emailChanged) {
            user.setEmailVerifiedAt(null);
        }
        user.incrementTokenVersion();
        User saved = userRepository.save(user);
        audit(saved, AuditAction.USER_UPDATED, "Updated user profile", Map.of("emailChanged", emailChanged), clientIp);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public AdminUserResponse updateUserRoles(Long userId, UpdateUserRolesRequest request, String clientIp) {
        User user = findUser(userId);
        if (user.getStatus() == AccountStatus.INVITED) {
            throw new ConflictException("Invited user roles are managed by the invitation workflow");
        }
        Set<Role> roles = new HashSet<>(roleRepository.findAllByIdIn(request.roleIds()));
        if (roles.size() != request.roleIds().size()) {
            throw new BadRequestException("One or more role IDs do not exist");
        }
        if (roles.isEmpty()) {
            throw new BadRequestException("At least one role must be assigned");
        }
        boolean isSuperAdmin = user.hasRole(SystemRole.SUPER_ADMIN);
        boolean retainsSuperAdmin = roles.stream().anyMatch(role -> role.getName().equals(SystemRole.SUPER_ADMIN));
        if (roles.stream().anyMatch(role -> role.getName().equals(SystemRole.SUPER_ADMIN)) && !isSuperAdmin) {
            throw new BadRequestException("The SUPER_ADMIN role can only be assigned through the secure bootstrap process");
        }
        if (isSuperAdmin && !retainsSuperAdmin) {
            throw new ConflictException("The SUPER_ADMIN role cannot be removed through user role updates");
        }

        user.setRoles(roles);
        user.incrementTokenVersion();
        User saved = userRepository.save(user);
        audit(saved, AuditAction.USER_ROLES_UPDATED, "Updated user roles",
                Map.of("roles", saved.getRoleNames()), clientIp);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public AdminUserResponse updateUserStatus(
            Long userId, UpdateUserStatusRequest request, String clientIp
    ) {
        User user = findUser(userId);
        AccountStatus nextStatus = request.status();
        if (nextStatus == AccountStatus.INVITED) {
            throw new BadRequestException("INVITED status is managed by the invitation workflow");
        }
        if (user.isProtectedAccount() && nextStatus != AccountStatus.ACTIVE) {
            throw new ConflictException("The protected Super Admin account cannot be suspended or deactivated");
        }
        if (user.getStatus() == AccountStatus.INVITED) {
            throw new ConflictException("Invited account status is managed by the invitation workflow");
        }
        if (user.hasRole(SystemRole.SUPER_ADMIN)
                && user.getStatus() == AccountStatus.ACTIVE
                && nextStatus != AccountStatus.ACTIVE) {
            if (userRepository.lockUsersByRoleNameAndStatus(
                    SystemRole.SUPER_ADMIN, AccountStatus.ACTIVE).size() <= 1) {
                throw new ConflictException("The last active Super Admin cannot be suspended or deactivated");
            }
        }
        AccountStatus previousStatus = user.getStatus();
        user.setStatus(nextStatus);
        user.incrementTokenVersion();
        User saved = userRepository.save(user);
        audit(saved, AuditAction.USER_STATUS_CHANGED, "Changed user account status",
                Map.of("from", previousStatus.name(), "to", nextStatus.name()), clientIp);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void deleteUser(Long userId, String clientIp) {
        User user = findUser(userId);
        if (user.isProtectedAccount()) {
            throw new ConflictException("The protected Super Admin account cannot be deleted");
        }
        if (user.hasRole(SystemRole.SUPER_ADMIN)
                && user.getStatus() == AccountStatus.ACTIVE) {
            if (userRepository.lockUsersByRoleNameAndStatus(
                    SystemRole.SUPER_ADMIN, AccountStatus.ACTIVE).size() <= 1) {
                throw new ConflictException("The last active Super Admin cannot be deleted");
            }
        }
        audit(user, AuditAction.USER_DELETED, "Deleted user account", Map.of("email", user.getEmail()), clientIp);
        userRepository.delete(user);
    }

    private User findUser(Long userId) {
        return userRepository.findWithRolesAndPermissionsById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private AdminUserResponse toResponse(User user) {
        return new AdminUserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getStatus(),
                user.getRoleNames(),
                user.getEffectivePermissionCodes(),
                user.getEmailVerifiedAt(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void audit(
            User target,
            AuditAction action,
            String summary,
            Map<String, Object> details,
            String clientIp
    ) {
        AuthenticatedUser actor = AuthenticatedUserContext.current();
        auditLogService.record(
                actor == null ? null : actor.getId(),
                actor == null ? "SYSTEM" : actor.getUsername(),
                action,
                AuditTargetType.USER,
                String.valueOf(target.getId()),
                summary,
                details,
                clientIp
        );
    }
}
