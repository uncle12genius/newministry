package com.ministry.api.modules.auth.service;

import com.ministry.api.modules.auth.dto.AuthResponse;
import com.ministry.api.modules.auth.dto.AcceptInvitationRequest;
import com.ministry.api.modules.auth.dto.ForgotPasswordRequest;
import com.ministry.api.modules.auth.dto.InvitationValidationResponse;
import com.ministry.api.modules.auth.dto.LoginRequest;
import com.ministry.api.modules.auth.dto.ResetPasswordRequest;
import com.ministry.api.modules.auth.dto.UserProfileResponse;
import com.ministry.api.security.service.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface AuthService {

    AuthResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse);

    AuthResponse refresh(HttpServletRequest httpRequest, HttpServletResponse httpResponse);

    void logout(AuthenticatedUser currentUser, HttpServletRequest httpRequest, HttpServletResponse httpResponse);

    UserProfileResponse getCurrentUser(AuthenticatedUser currentUser);

    void forgotPassword(ForgotPasswordRequest request, HttpServletRequest httpRequest);

    void resetPassword(ResetPasswordRequest request, HttpServletResponse httpResponse);

    InvitationValidationResponse validateInvitation(String token);

    void acceptInvitation(AcceptInvitationRequest request, HttpServletRequest httpRequest);
}
