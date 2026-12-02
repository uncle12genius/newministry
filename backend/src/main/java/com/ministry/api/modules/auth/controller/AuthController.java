package com.ministry.api.modules.auth.controller;

import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.modules.auth.dto.AuthResponse;
import com.ministry.api.modules.auth.dto.AcceptInvitationRequest;
import com.ministry.api.modules.auth.dto.ForgotPasswordRequest;
import com.ministry.api.modules.auth.dto.InvitationValidationResponse;
import com.ministry.api.modules.auth.dto.InvitationTokenRequest;
import com.ministry.api.modules.auth.dto.LoginRequest;
import com.ministry.api.modules.auth.dto.ResetPasswordRequest;
import com.ministry.api.modules.auth.dto.UserProfileResponse;
import com.ministry.api.modules.auth.service.AuthService;
import com.ministry.api.security.service.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("${app.api.base-path}/auth")
@Tag(name = "Authentication", description = "Administrator authentication, token lifecycle, and password recovery")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/csrf")
    @SecurityRequirements
    @Operation(
            summary = "Initialize CSRF token cookie",
            description = "Issues the XSRF-TOKEN cookie required when calling cookie-authenticated /refresh or /logout endpoints."
    )
    public ResponseEntity<ApiResponse<Map<String, String>>> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok(ApiResponse.ok(
                Map.of(
                        "headerName", csrfToken.getHeaderName(),
                        "token", csrfToken.getToken()
                ),
                "CSRF token initialized"
        ));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(
            summary = "Administrator login",
            description = "Authenticates an active administrator with email and password, returning a short-lived JWT access token and setting an HttpOnly refresh token cookie."
    )
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            CsrfToken csrfToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        // Materialize CSRF token cookie on login so the SPA has XSRF-TOKEN ready for refresh/logout
        httpResponse.setHeader("X-CSRF-TOKEN", csrfToken.getToken());
        AuthResponse response = authService.login(request, httpRequest, httpResponse);
        return ResponseEntity.ok(ApiResponse.ok(response, "Login successful"));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(
            summary = "Refresh access token",
            description = "Rotates the HttpOnly refresh token cookie and issues a fresh JWT access token. Requires matching X-XSRF-TOKEN header."
    )
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            CsrfToken csrfToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        httpResponse.setHeader("X-CSRF-TOKEN", csrfToken.getToken());
        AuthResponse response = authService.refresh(httpRequest, httpResponse);
        return ResponseEntity.ok(ApiResponse.ok(response, "Token refreshed successfully"));
    }

    @PostMapping("/logout")
    @Operation(
            summary = "Logout and revoke session",
            description = "Revokes the refresh token family, invalidates active JWT access tokens via token version increment, and clears the refresh cookie. Requires matching X-XSRF-TOKEN header."
    )
    public ResponseEntity<ApiResponse<Void>> logout(
            @AuthenticationPrincipal AuthenticatedUser currentUser,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        authService.logout(currentUser, httpRequest, httpResponse);
        return ResponseEntity.ok(ApiResponse.okMessage("Logged out successfully"));
    }

    @GetMapping("/me")
    @Operation(
            summary = "Get current authenticated administrator",
            description = "Returns the authenticated administrator's profile, assigned role, and effective permissions."
    )
    public ResponseEntity<ApiResponse<UserProfileResponse>> me(
            @AuthenticationPrincipal AuthenticatedUser currentUser
    ) {
        UserProfileResponse profile = authService.getCurrentUser(currentUser);
        return ResponseEntity.ok(ApiResponse.ok(profile, "Authenticated user retrieved"));
    }

    @PostMapping("/forgot-password")
    @SecurityRequirements
    @Operation(
            summary = "Request password reset link",
            description = "Sends a single-use, time-limited password reset link if an active administrator account matches the email."
    )
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        authService.forgotPassword(request, httpRequest);
        return ResponseEntity.ok(ApiResponse.okMessage(
                "If an active account exists for that email address, a password reset link has been sent."
        ));
    }

    @PostMapping("/reset-password")
    @SecurityRequirements
    @Operation(
            summary = "Reset password with token",
            description = "Validates a single-use password reset token, updates the password hash, and revokes existing sessions."
    )
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletResponse httpResponse
    ) {
        authService.resetPassword(request, httpResponse);
        return ResponseEntity.ok(ApiResponse.okMessage("Password has been reset successfully"));
    }

    @PostMapping("/invitations/validate")
    @SecurityRequirements
    @Operation(summary = "Validate administrator invitation")
    public ResponseEntity<ApiResponse<InvitationValidationResponse>> validateInvitation(
            @Valid @RequestBody InvitationTokenRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                authService.validateInvitation(request.token()), "Invitation is valid"
        ));
    }

    @PostMapping("/invitations/accept")
    @SecurityRequirements
    @Operation(summary = "Accept administrator invitation")
    public ResponseEntity<ApiResponse<Void>> acceptInvitation(
            @Valid @RequestBody AcceptInvitationRequest request,
            HttpServletRequest httpRequest
    ) {
        authService.acceptInvitation(request, httpRequest);
        return ResponseEntity.ok(ApiResponse.okMessage("Invitation accepted; you can now sign in"));
    }

}
