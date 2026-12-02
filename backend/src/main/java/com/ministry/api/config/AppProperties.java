package com.ministry.api.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @Valid ApiProperties api,
        @Valid FrontendProperties frontend,
        @Valid CorsProperties cors,
        @Valid JwtProperties jwt,
        @Valid AuthProperties auth,
        @Valid BootstrapProperties bootstrap,
        @Valid InvitationProperties invitation,
        @Valid MailProperties mail,
        @Valid EmailDeliveryProperties emailDelivery,
        @Valid StorageProperties storage,
        @Valid OrderProperties orders
) {
    public record ApiProperties(
            @NotBlank String basePath
    ) {}

    public record FrontendProperties(
            @NotBlank String baseUrl
    ) {}

    public record CorsProperties(
            @NotEmpty List<String> allowedOrigins,
            @NotEmpty List<String> allowedMethods,
            @NotEmpty List<String> allowedHeaders,
            List<String> exposedHeaders,
            boolean allowCredentials,
            @Positive long maxAgeSeconds
    ) {}

    public record JwtProperties(
            @NotBlank(message = "JWT_SECRET environment variable must be configured")
            String secret,
            @NotBlank String issuer,
            @Positive long accessExpirationMs,
            @Positive long refreshExpirationMs
    ) {}

    public record AuthProperties(
            @NotBlank String refreshCookieName,
            boolean refreshCookieSecure,
            @NotBlank String refreshCookieSameSite,
            @Positive long passwordResetExpirationMs,
            @Positive int loginMaxAttempts,
            @Positive long loginWindowSeconds,
            @Positive long loginLockoutSeconds
    ) {}

    public record BootstrapProperties(
            @Valid SuperAdminProperties superAdmin
    ) {
        public record SuperAdminProperties(
                boolean enabled,
                String email,
                String password,
                @NotBlank String fullName
        ) {}
    }

    public record InvitationProperties(
            @Positive long expirationHours
    ) {}

    public record MailProperties(
            @NotBlank String fromAddress,
            @NotBlank String fromName
    ) {}

    public record EmailDeliveryProperties(
            @NotBlank(message = "EMAIL_OUTBOX_ENCRYPTION_KEY must be configured")
            String encryptionKey,
            @Positive int batchSize,
            @Positive int maxAutomaticAttempts,
            @Positive long retryBaseSeconds,
            @Positive long maxRetrySeconds,
            @Positive long ebookLinkExpirationHours,
            @Positive int ebookLinkMaxDownloads,
            @Positive long maxEbookAttachmentBytes,
            @NotBlank String publicApiBaseUrl
    ) {}

    public record StorageProperties(
            @NotBlank String localRoot,
            @Positive long maxFileSizeBytes,
            @NotEmpty List<String> allowedExtensions,
            @NotEmpty List<String> allowedContentTypes
    ) {}

    public record OrderProperties(
            @NotBlank(message = "ORDER_PAYMENT_DATA_ENCRYPTION_KEY must be configured")
            String paymentDataEncryptionKey,
            @Positive long reservationMinutes
    ) {}
}
