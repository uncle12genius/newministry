package com.ministry.api.security.jwt;

import com.ministry.api.config.AppProperties;
import com.ministry.api.security.service.AuthenticatedUser;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtServiceConfigurationTest {

    @Test
    void initializesWithStandardBase64SecretOfAtLeast32Bytes() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);

        assertDoesNotThrow(() -> service(secret).init());
    }

    @Test
    void rejectsBase64UrlSecretWithActionableMessage() {
        byte[] keyBytes = new byte[32];
        Arrays.fill(keyBytes, (byte) 0xff);
        String secret = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(keyBytes);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service(secret).init()
        );

        assertTrue(exception.getMessage().contains("Base64URL"));
    }

    @Test
    void rejectsStandardBase64SecretShorterThan32Bytes() {
        String secret = Base64.getEncoder().encodeToString(new byte[31]);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service(secret).init()
        );

        assertTrue(exception.getMessage().contains("32 bytes"));
    }

    @Test
    void rejectsMalformedBase64Secret() {
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service("not-base64!").init()
        );

        assertTrue(exception.getMessage().contains("standard Base64"));
    }

    @Test
    void generatedAccessTokenValidatesAndTamperedTokenIsRejected() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        JwtService jwtService = service(secret);
        jwtService.init();
        AuthenticatedUser user = authenticatedUser();

        String token = jwtService.generateAccessToken(user);
        String[] tokenParts = token.split("\\.");
        String signature = tokenParts[2];
        tokenParts[2] = (signature.charAt(0) == 'A' ? 'B' : 'A')
                + signature.substring(1);
        String tamperedToken = String.join(".", tokenParts);

        assertTrue(jwtService.isAccessTokenValid(token, user));
        assertFalse(jwtService.isAccessTokenValid(tamperedToken, user));
        assertFalse(jwtService.isAccessTokenValid("malformed-token", user));
    }

    @Test
    void rejectsExpiredAccessToken() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        JwtService jwtService = service(secret);
        jwtService.init();
        AuthenticatedUser user = authenticatedUser();
        Instant now = Instant.now();
        String expiredToken = io.jsonwebtoken.Jwts.builder()
                .claim("tv", user.getTokenVersion())
                .claim("type", "ACCESS")
                .subject(user.getUsername())
                .issuer("ministry-api")
                .issuedAt(Date.from(now.minusSeconds(120)))
                .expiration(Date.from(now.minusSeconds(60)))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(
                        Base64.getDecoder().decode(secret)
                ))
                .compact();

        assertFalse(jwtService.isAccessTokenValid(expiredToken, user));
    }

    private AuthenticatedUser authenticatedUser() {
        AuthenticatedUser user = mock(AuthenticatedUser.class);
        when(user.getId()).thenReturn(1L);
        when(user.getUsername()).thenReturn("admin@example.org");
        when(user.getRoles()).thenReturn(Set.of("ADMIN"));
        when(user.getPermissions()).thenReturn(Set.of("USER_VIEW"));
        when(user.getTokenVersion()).thenReturn(3L);
        when(user.isEnabled()).thenReturn(true);
        when(user.isAccountNonLocked()).thenReturn(true);
        return user;
    }

    private JwtService service(String secret) {
        AppProperties.JwtProperties jwtProperties = new AppProperties.JwtProperties(
                secret,
                "ministry-api",
                900_000,
                604_800_000
        );
        AppProperties properties = new AppProperties(
                null,
                null,
                null,
                jwtProperties,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        return new JwtService(properties);
    }
}
