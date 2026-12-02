package com.ministry.api.modules.auth.mapper;

import com.ministry.api.modules.auth.dto.AuthResponse;
import com.ministry.api.modules.auth.dto.UserProfileResponse;
import com.ministry.api.modules.users.User;
import org.springframework.stereotype.Component;

@Component
public class AuthMapper {

    public UserProfileResponse toUserProfile(User user) {
        return new UserProfileResponse(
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

    public AuthResponse toAuthResponse(String accessToken, long expiresInSeconds, User user) {
        return new AuthResponse(
                accessToken,
                "Bearer",
                expiresInSeconds,
                toUserProfile(user)
        );
    }
}
