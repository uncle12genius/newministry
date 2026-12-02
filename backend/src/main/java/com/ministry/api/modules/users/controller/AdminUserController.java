package com.ministry.api.modules.users.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.dto.AdminUserResponse;
import com.ministry.api.modules.users.dto.UpdateUserRequest;
import com.ministry.api.modules.users.dto.UpdateUserRolesRequest;
import com.ministry.api.modules.users.dto.UpdateUserStatusRequest;
import com.ministry.api.modules.users.service.UserManagementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${app.api.base-path}/admin/users")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminUserController {

    private final UserManagementService userManagementService;

    public AdminUserController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<AdminUserResponse>>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long roleId,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                userManagementService.listUsers(search, roleId, status, page, size), "Users retrieved"
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AdminUserResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(userManagementService.getUser(id), "User retrieved"));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<AdminUserResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                userManagementService.updateUser(id, request, servletRequest.getRemoteAddr()), "User updated"
        ));
    }

    @PatchMapping("/{id}/roles")
    public ResponseEntity<ApiResponse<AdminUserResponse>> updateRoles(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRolesRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                userManagementService.updateUserRoles(id, request, servletRequest.getRemoteAddr()), "User roles updated"
        ));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ApiResponse<AdminUserResponse>> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                userManagementService.updateUserStatus(id, request, servletRequest.getRemoteAddr()), "User status updated"
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id, HttpServletRequest servletRequest) {
        userManagementService.deleteUser(id, servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.okMessage("User deleted"));
    }
}
