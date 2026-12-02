package com.ministry.api.modules.auth.security;

import com.ministry.api.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.Optional;

@Component
public class RefreshCookieService {

    private final AppProperties.AuthProperties authProperties;
    private final AppProperties.JwtProperties jwtProperties;
    private final String cookiePath;

    public RefreshCookieService(AppProperties appProperties) {
        this.authProperties = appProperties.auth();
        this.jwtProperties = appProperties.jwt();
        this.cookiePath = appProperties.api().basePath() + "/auth";
    }

    public void addRefreshCookie(HttpServletResponse response, String rawRefreshToken) {
        ResponseCookie cookie = buildCookie(
                rawRefreshToken,
                Duration.ofMillis(jwtProperties.refreshExpirationMs())
        );
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clearRefreshCookie(HttpServletResponse response) {
        ResponseCookie cookie = buildCookie("", Duration.ZERO);
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public Optional<String> extractRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        String targetName = authProperties.refreshCookieName();
        for (Cookie cookie : cookies) {
            if (targetName.equals(cookie.getName()) && StringUtils.hasText(cookie.getValue())) {
                return Optional.of(cookie.getValue().trim());
            }
        }
        return Optional.empty();
    }

    private ResponseCookie buildCookie(String value, Duration maxAge) {
        ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(authProperties.refreshCookieName(), value)
                .httpOnly(true)
                .secure(authProperties.refreshCookieSecure())
                .path(cookiePath)
                .maxAge(maxAge)
                .sameSite(authProperties.refreshCookieSameSite());

        return builder.build();
    }
}
