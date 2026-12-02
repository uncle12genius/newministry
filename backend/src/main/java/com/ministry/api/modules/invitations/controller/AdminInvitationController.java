package com.ministry.api.modules.invitations.controller;

import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.invitations.InvitationStatus;
import com.ministry.api.modules.invitations.dto.CreateInvitationRequest;
import com.ministry.api.modules.invitations.dto.InvitationResponse;
import com.ministry.api.modules.invitations.service.InvitationService;
import com.ministry.api.security.service.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("${app.api.base-path}/admin/invitations")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class AdminInvitationController {

    private final InvitationService invitationService;

    public AdminInvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<InvitationResponse>> create(
            @Valid @RequestBody CreateInvitationRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                invitationService.create(request, actor, servletRequest.getRemoteAddr()),
                "Invitation created"
        ));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<InvitationResponse>>> list(
            @RequestParam(required = false) InvitationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                invitationService.list(status, page, size), "Invitations retrieved"
        ));
    }

    @PostMapping("/{id}/resend")
    public ResponseEntity<ApiResponse<InvitationResponse>> resend(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                invitationService.resend(id, actor, servletRequest.getRemoteAddr()), "Invitation resent"
        ));
    }

    @PostMapping("/{id}/revoke")
    public ResponseEntity<ApiResponse<Void>> revoke(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUser actor,
            HttpServletRequest servletRequest
    ) {
        invitationService.revoke(id, actor, servletRequest.getRemoteAddr());
        return ResponseEntity.ok(ApiResponse.okMessage("Invitation revoked"));
    }
}
