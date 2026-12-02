package com.ministry.api.modules.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ministry.api.common.exception.ErrorCode;
import com.ministry.api.common.response.ApiError;
import com.ministry.api.common.response.ApiResponse;
import com.ministry.api.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class OriginValidationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(OriginValidationFilter.class);

    private final Set<String> allowedOrigins;
    private final String refreshPath;
    private final String logoutPath;
    private final ObjectMapper objectMapper;

    public OriginValidationFilter(AppProperties appProperties, ObjectMapper objectMapper) {
        this.allowedOrigins = appProperties.cors().allowedOrigins().stream()
                .map(String::trim)
                .map(this::normalizeOrigin)
                .collect(Collectors.toSet());
        String basePath = appProperties.api().basePath();
        this.refreshPath = basePath + "/auth/refresh";
        this.logoutPath = basePath + "/auth/logout";
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        String uri = request.getRequestURI();
        return !refreshPath.equals(uri) && !logoutPath.equals(uri);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        String candidateOrigin = StringUtils.hasText(origin)
                ? normalizeOrigin(origin)
                : extractOriginFromReferer(request.getHeader(HttpHeaders.REFERER));

        if (candidateOrigin != null && !allowedOrigins.contains(candidateOrigin)) {
            log.warn("Blocked cookie-authenticated request from untrusted origin '{}' on {}",
                    candidateOrigin, request.getRequestURI());
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            ApiResponse<Void> body = ApiResponse.error(
                    ApiError.of(ErrorCode.FORBIDDEN.name(), "Untrusted request origin"),
                    request.getRequestURI()
            );
            objectMapper.writeValue(response.getOutputStream(), body);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String extractOriginFromReferer(String referer) {
        if (!StringUtils.hasText(referer)) {
            return null;
        }
        return normalizeOrigin(referer);
    }

    private String normalizeOrigin(String url) {
        try {
            URI uri = URI.create(url.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                return url.trim();
            }
            int port = uri.getPort();
            return port > 0
                    ? uri.getScheme().toLowerCase() + "://" + uri.getHost().toLowerCase() + ":" + port
                    : uri.getScheme().toLowerCase() + "://" + uri.getHost().toLowerCase();
        } catch (IllegalArgumentException ex) {
            return url.trim();
        }
    }
}
