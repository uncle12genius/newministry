package com.ministry.api.modules.auth.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ForbiddenException;
import com.ministry.api.common.exception.UnauthorizedException;
import com.ministry.api.common.util.TokenHashUtils;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.auth.dto.AcceptInvitationRequest;
import com.ministry.api.modules.auth.dto.AuthResponse;
import com.ministry.api.modules.auth.dto.ForgotPasswordRequest;
import com.ministry.api.modules.auth.dto.InvitationValidationResponse;
import com.ministry.api.modules.auth.dto.LoginRequest;
import com.ministry.api.modules.auth.dto.ResetPasswordRequest;
import com.ministry.api.modules.auth.dto.UserProfileResponse;
import com.ministry.api.modules.auth.entity.PasswordResetToken;
import com.ministry.api.modules.auth.entity.RefreshToken;
import com.ministry.api.modules.auth.mapper.AuthMapper;
import com.ministry.api.modules.auth.repository.PasswordResetTokenRepository;
import com.ministry.api.modules.auth.repository.RefreshTokenRepository;
import com.ministry.api.modules.invitations.InvitationStatus;
import com.ministry.api.modules.invitations.entity.UserInvitation;
import com.ministry.api.modules.invitations.repository.UserInvitationRepository;
import com.ministry.api.modules.auth.security.LoginRateLimiter;
import com.ministry.api.modules.auth.security.RefreshCookieService;
import com.ministry.api.modules.notifications.EmailMessage;
import com.ministry.api.modules.notifications.EmailService;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.User;
import com.ministry.api.modules.users.UserRepository;
import com.ministry.api.security.jwt.JwtService;
import com.ministry.api.security.service.AuthenticatedUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final int REFRESH_TOKEN_BYTES = 48;
    private static final int RESET_TOKEN_BYTES = 32;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final UserInvitationRepository userInvitationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshCookieService refreshCookieService;
    private final LoginRateLimiter loginRateLimiter;
    private final EmailService emailService;
    private final AuthMapper authMapper;
    private final AppProperties appProperties;
    private final AuditLogService auditLogService;

    public AuthServiceImpl(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            UserInvitationRepository userInvitationRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshCookieService refreshCookieService,
            LoginRateLimiter loginRateLimiter,
            EmailService emailService,
            AuthMapper authMapper,
            AppProperties appProperties,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.userInvitationRepository = userInvitationRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshCookieService = refreshCookieService;
        this.loginRateLimiter = loginRateLimiter;
        this.emailService = emailService;
        this.authMapper = authMapper;
        this.appProperties = appProperties;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String clientIp = extractClientIp(httpRequest);

        loginRateLimiter.assertAllowed(clientIp, normalizedEmail);

        AuthenticatedUser authenticatedUser;
        try {
            var authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(normalizedEmail, request.password())
            );
            authenticatedUser = (AuthenticatedUser) authentication.getPrincipal();
        } catch (BadCredentialsException | DisabledException | LockedException | UsernameNotFoundException ex) {
            loginRateLimiter.recordFailure(clientIp, normalizedEmail);
            throw new UnauthorizedException("Invalid email address or password");
        }

        User user = userRepository.findWithRolesAndPermissionsById(authenticatedUser.getId())
                .orElseThrow(() -> new UnauthorizedException("Invalid email address or password"));
        if (user.getStatus() != AccountStatus.ACTIVE) {
            loginRateLimiter.recordFailure(clientIp, normalizedEmail);
            throw new UnauthorizedException("Invalid email address or password");
        }

        loginRateLimiter.reset(clientIp, normalizedEmail);

        Instant now = Instant.now();
        user.setLastLoginAt(now);
        user = userRepository.save(user);

        String familyId = UUID.randomUUID().toString();
        String rawRefreshToken = issueRefreshToken(user, familyId, httpRequest, now);
        refreshCookieService.addRefreshCookie(httpResponse, rawRefreshToken);

        String accessToken = jwtService.generateAccessToken(new AuthenticatedUser(user));
        log.info("Administrator login succeeded for userId={}", user.getId());

        return authMapper.toAuthResponse(accessToken, jwtService.getAccessExpirationSeconds(), user);
    }

    @Override
    @Transactional(noRollbackFor = {UnauthorizedException.class, ForbiddenException.class})
    public AuthResponse refresh(HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String rawRefreshToken = refreshCookieService.extractRefreshToken(httpRequest)
                .orElseThrow(() -> {
                    refreshCookieService.clearRefreshCookie(httpResponse);
                    return new UnauthorizedException("Refresh token cookie is missing");
                });

        String tokenHash = TokenHashUtils.sha256Hex(rawRefreshToken);
        RefreshToken storedToken = refreshTokenRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> {
                    refreshCookieService.clearRefreshCookie(httpResponse);
                    return new UnauthorizedException("Invalid refresh token");
                });

        Instant now = Instant.now();
        User user = userRepository.findWithRolesAndPermissionsById(storedToken.getUser().getId())
                .orElseThrow(() -> new UnauthorizedException("Refresh token account no longer exists"));
        storedToken.setUser(user);

        if (storedToken.isRevoked()) {
            refreshTokenRepository.revokeFamily(storedToken.getFamilyId(), now);
            user.incrementTokenVersion();
            userRepository.save(user);
            refreshCookieService.clearRefreshCookie(httpResponse);
            log.warn("Refresh token reuse detected for userId={}, familyId={}", user.getId(), storedToken.getFamilyId());
            throw new UnauthorizedException("Refresh token has already been revoked");
        }

        if (storedToken.isExpired(now)) {
            storedToken.setRevokedAt(now);
            refreshTokenRepository.save(storedToken);
            refreshCookieService.clearRefreshCookie(httpResponse);
            throw new UnauthorizedException("Refresh token has expired");
        }

        if (user.getStatus() != AccountStatus.ACTIVE) {
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
            user.incrementTokenVersion();
            userRepository.save(user);
            refreshCookieService.clearRefreshCookie(httpResponse);
            throw new ForbiddenException("Account is not active (status: " + user.getStatus().name() + ")");
        }

        String rawNextRefreshToken = TokenHashUtils.generateOpaqueToken(REFRESH_TOKEN_BYTES);
        String nextHash = TokenHashUtils.sha256Hex(rawNextRefreshToken);

        storedToken.setRevokedAt(now);
        storedToken.setReplacedByTokenHash(nextHash);
        refreshTokenRepository.save(storedToken);

        RefreshToken nextToken = new RefreshToken();
        nextToken.setUser(user);
        nextToken.setTokenHash(nextHash);
        nextToken.setFamilyId(storedToken.getFamilyId());
        nextToken.setExpiresAt(now.plusMillis(appProperties.jwt().refreshExpirationMs()));
        nextToken.setCreatedByIp(extractClientIp(httpRequest));
        nextToken.setUserAgent(truncateUserAgent(httpRequest.getHeader(HttpHeaders.USER_AGENT)));
        refreshTokenRepository.save(nextToken);

        refreshCookieService.addRefreshCookie(httpResponse, rawNextRefreshToken);
        String accessToken = jwtService.generateAccessToken(new AuthenticatedUser(user));

        return authMapper.toAuthResponse(accessToken, jwtService.getAccessExpirationSeconds(), user);
    }

    @Override
    @Transactional
    public void logout(AuthenticatedUser currentUser, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        Instant now = Instant.now();
        Optional<String> cookieToken = refreshCookieService.extractRefreshToken(httpRequest);
        boolean currentUserSessionRevoked = false;

        if (cookieToken.isPresent()) {
            String tokenHash = TokenHashUtils.sha256Hex(cookieToken.get());
            Optional<RefreshToken> storedToken = refreshTokenRepository.findWithUserByTokenHash(tokenHash);
            if (storedToken.isPresent()) {
                RefreshToken refreshToken = storedToken.get();
                User tokenUser = refreshToken.getUser();
                if (currentUser == null || currentUser.getId().equals(tokenUser.getId())) {
                    refreshTokenRepository.revokeFamily(refreshToken.getFamilyId(), now);
                    tokenUser.incrementTokenVersion();
                    userRepository.save(tokenUser);
                    currentUserSessionRevoked = currentUser != null;
                }
            }
        }

        if (currentUser != null && !currentUserSessionRevoked) {
            userRepository.findByEmailIgnoreCase(currentUser.getUsername()).ifPresent(user -> {
                refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
                user.incrementTokenVersion();
                userRepository.save(user);
            });
        }

        refreshCookieService.clearRefreshCookie(httpResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentUser(AuthenticatedUser currentUser) {
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findWithRolesAndPermissionsByEmailIgnoreCase(currentUser.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenException("Account is not active");
        }
        return authMapper.toUserProfile(user);
    }

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String clientIp = extractClientIp(httpRequest);

        loginRateLimiter.assertAllowed(clientIp, "forgot-password:" + normalizedEmail);
        loginRateLimiter.recordFailure(clientIp, "forgot-password:" + normalizedEmail);

        Optional<User> optionalUser = userRepository.findWithRolesAndPermissionsByEmailIgnoreCase(normalizedEmail);
        if (optionalUser.isEmpty()) {
            return;
        }

        User user = optionalUser.get();
        if (user.getStatus() != AccountStatus.ACTIVE) {
            log.info("Skipped password reset email for non-active userId={}, status={}", user.getId(), user.getStatus());
            return;
        }

        Instant now = Instant.now();
        passwordResetTokenRepository.invalidateAllActiveByUserId(user.getId(), now);

        String rawResetToken = TokenHashUtils.generateOpaqueToken(RESET_TOKEN_BYTES);
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(TokenHashUtils.sha256Hex(rawResetToken));
        resetToken.setExpiresAt(now.plusMillis(appProperties.auth().passwordResetExpirationMs()));
        resetToken.setRequestedIp(clientIp);
        passwordResetTokenRepository.save(resetToken);

        String frontendBase = appProperties.frontend().baseUrl().replaceAll("/+$", "");
        String resetUrl = frontendBase + "/reset-password?token="
                + URLEncoder.encode(rawResetToken, StandardCharsets.UTF_8);
        long expiryMinutes = Math.max(1L, appProperties.auth().passwordResetExpirationMs() / 60_000L);

        emailService.sendTemplatedEmail(new EmailMessage(
                user.getEmail(),
                "Reset Your Ministry Administration Password",
                "email/password-reset",
                Map.of(
                        "fullName", user.getFullName(),
                        "resetUrl", resetUrl,
                        "expiryMinutes", expiryMinutes
                ),
                NotificationType.PASSWORD_RESET,
                null,
                null,
                "password-reset:" + TokenHashUtils.sha256Hex(rawResetToken)
        ));
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request, HttpServletResponse httpResponse) {
        String tokenHash = TokenHashUtils.sha256Hex(request.token().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findWithUserByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Password reset token is invalid or has expired"));

        Instant now = Instant.now();
        if (resetToken.isUsed() || resetToken.isExpired(now)) {
            throw new BadRequestException("Password reset token is invalid or has expired");
        }

        User user = resetToken.getUser();
        if (user.getStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenException("Account is not active and cannot reset password");
        }

        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.incrementTokenVersion();
        userRepository.save(user);

        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
        refreshCookieService.clearRefreshCookie(httpResponse);
        log.info("Password reset completed for userId={}", user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public InvitationValidationResponse validateInvitation(String token) {
        String tokenHash = TokenHashUtils.sha256Hex(token.trim());
        UserInvitation invitation = userInvitationRepository.findWithRolesByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invitation is invalid or has expired"));
        Instant now = Instant.now();
        if (invitation.resolveEffectiveStatus(now) != InvitationStatus.PENDING
                || !invitation.getExpiresAt().isAfter(now)
                || invitation.getUser().getStatus() != AccountStatus.INVITED) {
            throw new BadRequestException("Invitation is invalid or has expired");
        }
        Set<String> roleNames = invitation.getAssignedRoles().stream()
                .map(role -> role.getName())
                .collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
        return new InvitationValidationResponse(
                invitation.getFullName(), invitation.getEmail(), roleNames, invitation.getExpiresAt()
        );
    }

    @Override
    @Transactional
    public void acceptInvitation(AcceptInvitationRequest request, HttpServletRequest httpRequest) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new BadRequestException("Password and confirmation do not match");
        }
        String tokenHash = TokenHashUtils.sha256Hex(request.token().trim());
        UserInvitation invitation = userInvitationRepository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invitation is invalid or has expired"));
        Instant now = Instant.now();
        if (invitation.getStatus() != InvitationStatus.PENDING
                || !invitation.getExpiresAt().isAfter(now)
                || invitation.getUser().getStatus() != AccountStatus.INVITED) {
            throw new BadRequestException("Invitation is invalid or has expired");
        }

        User user = invitation.getUser();
        user.setFullName(invitation.getFullName());
        user.setEmail(invitation.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(now);
        user.setRoles(invitation.getAssignedRoles());
        user.incrementTokenVersion();
        userRepository.save(user);

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitation.setAcceptedAt(now);
        invitation.setTokenHash(TokenHashUtils.sha256Hex(TokenHashUtils.generateOpaqueToken(RESET_TOKEN_BYTES)));
        userInvitationRepository.save(invitation);
        emailService.cancelPendingInvitationEmails(invitation.getId());

        auditLogService.record(
                user.getId(),
                user.getEmail(),
                AuditAction.INVITATION_ACCEPTED,
                AuditTargetType.INVITATION,
                String.valueOf(invitation.getId()),
                "Administrator invitation accepted and account activated",
                Map.of("email", user.getEmail()),
                extractClientIp(httpRequest)
        );
        emailService.sendTemplatedEmail(new EmailMessage(
                user.getEmail(),
                "Your Ministry Administration account is active",
                "email/account-activated",
                Map.of("fullName", user.getFullName()),
                NotificationType.ACCOUNT_ACTIVATION,
                null,
                invitation.getId(),
                "account-activated:" + invitation.getId()
        ));
        log.info("Administrator invitation accepted for userId={}, invitationId={}",
                user.getId(), invitation.getId());
    }

    private String issueRefreshToken(User user, String familyId, HttpServletRequest httpRequest, Instant now) {
        String rawToken = TokenHashUtils.generateOpaqueToken(REFRESH_TOKEN_BYTES);
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
        refreshToken.setFamilyId(familyId);
        refreshToken.setExpiresAt(now.plusMillis(appProperties.jwt().refreshExpirationMs()));
        refreshToken.setCreatedByIp(extractClientIp(httpRequest));
        refreshToken.setUserAgent(truncateUserAgent(httpRequest.getHeader(HttpHeaders.USER_AGENT)));
        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    private String extractClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null) {
            return "unknown";
        }
        return remoteAddr.length() > 45 ? remoteAddr.substring(0, 45) : remoteAddr;
    }

    private String truncateUserAgent(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        return userAgent.length() > 512 ? userAgent.substring(0, 512) : userAgent;
    }
}
