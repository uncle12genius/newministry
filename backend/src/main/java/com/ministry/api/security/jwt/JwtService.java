package com.ministry.api.security.jwt;

import com.ministry.api.config.AppProperties;
import com.ministry.api.security.service.AuthenticatedUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.DecodingException;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

@Service
public class JwtService {

    private static final String CLAIM_USER_ID = "uid";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_PERMISSIONS = "perms";
    private static final String CLAIM_TOKEN_VERSION = "tv";
    private static final String CLAIM_TOKEN_TYPE = "type";
    private static final String TOKEN_TYPE_ACCESS = "ACCESS";

    private static final int MIN_SECRET_BYTES = 32;

    private final AppProperties.JwtProperties jwtProperties;

    private SecretKey signingKey;

    public JwtService(AppProperties appProperties) {
        this.jwtProperties = appProperties.jwt();
    }

    @PostConstruct
    void init() {

        String secret = jwtProperties.secret();

        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "JWT_SECRET environment variable is missing or empty."
            );
        }

        byte[] keyBytes = decodeSecret(secret);

        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must contain at least 256 bits (32 bytes) after Base64 decoding."
            );
        }

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateAccessToken(AuthenticatedUser user) {

        Instant now = Instant.now();

        Instant expiry = now.plusMillis(
                jwtProperties.accessExpirationMs()
        );

        return Jwts.builder()
                .claims(Map.of(
                        CLAIM_USER_ID, user.getId(),
                        CLAIM_ROLES, user.getRoles(),
                        CLAIM_PERMISSIONS, user.getPermissions(),
                        CLAIM_TOKEN_VERSION, user.getTokenVersion(),
                        CLAIM_TOKEN_TYPE, TOKEN_TYPE_ACCESS
                ))
                .subject(user.getUsername())
                .issuer(jwtProperties.issuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey)
                .compact();
    }

    public long getAccessExpirationSeconds() {

        return Math.max(
                1L,
                jwtProperties.accessExpirationMs() / 1000L
        );
    }

    public String extractUsername(String token) {

        return parseAllClaims(token).getSubject();
    }

    public boolean isAccessTokenValid(
            String token,
            UserDetails userDetails
    ) {

        try {

            Claims claims = parseAllClaims(token);

            String subject = claims.getSubject();

            String tokenType = claims.get(
                    CLAIM_TOKEN_TYPE,
                    String.class
            );

            Date expiration = claims.getExpiration();

            if (subject == null
                    || !subject.equalsIgnoreCase(userDetails.getUsername())
                    || !TOKEN_TYPE_ACCESS.equals(tokenType)
                    || expiration == null
                    || !expiration.after(new Date())
                    || !userDetails.isEnabled()
                    || !userDetails.isAccountNonLocked()) {

                return false;
            }

            if (userDetails instanceof AuthenticatedUser authUser) {

                Number tokenVersionClaim = claims.get(
                        CLAIM_TOKEN_VERSION,
                        Number.class
                );

                return tokenVersionClaim != null
                        && tokenVersionClaim.longValue()
                        == authUser.getTokenVersion();
            }

            return true;

        } catch (JwtException | IllegalArgumentException ex) {

            return false;
        }
    }

    private Claims parseAllClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(jwtProperties.issuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private byte[] decodeSecret(String secret) {

        String normalizedSecret = secret.trim();

        if (normalizedSecret.indexOf('-') >= 0
                || normalizedSecret.indexOf('_') >= 0) {
            throw new IllegalStateException(
                    "JWT_SECRET uses Base64URL characters; provide standard Base64 "
                            + "encoding of at least 32 cryptographically random bytes."
            );
        }

        try {

            return Decoders.BASE64.decode(normalizedSecret);

        } catch (DecodingException | IllegalArgumentException ex) {

            throw new IllegalStateException(
                    "JWT_SECRET must be standard Base64 encoding of at least "
                            + "32 cryptographically random bytes.",
                    ex
            );
        }
    }
}