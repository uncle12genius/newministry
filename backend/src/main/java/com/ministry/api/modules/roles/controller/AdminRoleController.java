package com.ministry.api.modules.roles.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.roles.dto.CreateRoleRequest;
import com.ministry.api.modules.roles.dto.PermissionResponse;
import com.ministry.api.modules.roles.dto.RoleDetailResponse;
import com.ministry.api.modules.roles.dto.RoleResponse;
import com.ministry.api.modules.roles.dto.UpdateRoleRequest;
import com.ministry.api.modules.roles.service.RoleService;
import com.ministry.api.security.service.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("${app.api.base-path}/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminRoleController {

    private final RoleService roleService;

    public AdminRoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping("/roles")
    public ResponseEntity<ApiResponse<List<RoleResponse>>> listRoles() {
        return ResponseEntity.ok(ApiResponse.ok(roleService.listRoles(), "Roles retrieved"));
    }

    @PostMapping("/roles")
    public ResponseEntity<ApiResponse<RoleResponse>> createRole(
            @Valid @RequestBody CreateRoleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                roleService.createRole(request, actor, servletRequest.getRemoteAddr()), "Role created"
        ));
    }

    @GetMapping("/roles/{id}")
    public ResponseEntity<ApiResponse<RoleDetailResponse>> getRole(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(roleService.getRoleById(id), "Role retrieved"));
    }

    @PutMapping("/roles/{id}")
    public ResponseEntity<ApiResponse<RoleResponse>> updateRole(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRoleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                roleService.updateRole(id, request, actor, servletRequest.getRemoteAddr()), "Role updated"
        ));
    }

    @DeleteMapping("/roles/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRole(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        roleService.deleteRole(id, actor, servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.okMessage("Role deleted"));
    }

    @GetMapping("/permissions")
    public ResponseEntity<ApiResponse<List<PermissionResponse>>> listPermissions() {
        return ResponseEntity.ok(ApiResponse.ok(roleService.listPermissions(), "Permissions retrieved"));
    }
}
