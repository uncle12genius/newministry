package com.ministry.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class CorsConfig {

    private final AppProperties appProperties;

    public CorsConfig(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        AppProperties.CorsProperties corsProps = appProperties.cors();

        List<String> sanitizedOrigins = corsProps.allowedOrigins().stream()
                .map(String::trim)
                .filter(origin -> !origin.isEmpty() && !"*".equals(origin))
                .toList();

        if (sanitizedOrigins.isEmpty()) {
            throw new IllegalStateException("At least one explicit CORS allowed origin must be configured (wildcard '*' is disallowed).");
        }

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(sanitizedOrigins);
        configuration.setAllowedMethods(corsProps.allowedMethods());
        configuration.setAllowedHeaders(corsProps.allowedHeaders());
        configuration.setExposedHeaders(corsProps.exposedHeaders() != null ? corsProps.exposedHeaders() : List.of());
        configuration.setAllowCredentials(corsProps.allowCredentials());
        configuration.setMaxAge(corsProps.maxAgeSeconds());

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
