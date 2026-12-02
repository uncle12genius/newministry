package com.ministry.api.modules.invitations.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.common.util.TokenHashUtils;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.invitations.EmailDeliveryStatus;
import com.ministry.api.modules.invitations.InvitationStatus;
import com.ministry.api.modules.invitations.dto.CreateInvitationRequest;
import com.ministry.api.modules.invitations.dto.InvitationResponse;
import com.ministry.api.modules.invitations.entity.UserInvitation;
import com.ministry.api.modules.invitations.repository.UserInvitationRepository;
import com.ministry.api.modules.notifications.EmailMessage;
import com.ministry.api.modules.notifications.EmailService;
import com.ministry.api.modules.notifications.NotificationType;
import com.ministry.api.modules.roles.Role;
import com.ministry.api.modules.roles.RoleRepository;
import com.ministry.api.modules.roles.SystemRole;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.User;
import com.ministry.api.modules.users.UserRepository;
import com.ministry.api.security.service.AuthenticatedUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class InvitationServiceImpl implements InvitationService {

    private static final int TOKEN_BYTES = 32;

    private final UserInvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final AuditLogService auditLogService;
    private final AppProperties appProperties;

    public InvitationServiceImpl(
            UserInvitationRepository invitationRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            org.springframework.security.crypto.password.PasswordEncoder passwordEncoder,
            EmailService emailService,
            AuditLogService auditLogService,
            AppProperties appProperties
    ) {
        this.invitationRepository = invitationRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.auditLogService = auditLogService;
        this.appProperties = appProperties;
    }

    @Override
    @Transactional
    public InvitationResponse create(
            CreateInvitationRequest request, AuthenticatedUser actor, String clientIp
    ) {
        String email = normalizeEmail(request.email());
        Instant now = Instant.now();
        User existingUser = userRepository.findByEmailIgnoreCaseForUpdate(email).orElse(null);
        if (invitationRepository.existsActivePendingByEmail(email, now)) {
            throw new ConflictException("An account or active invitation already exists for this email address");
        }

        Set<Role> roles = resolveInviteRoles(request.roleIds());
        User user;
        if (existingUser == null) {
            user = new User();
            user.setEmail(email);
            user.setStatus(AccountStatus.INVITED);
            user.setPasswordHash(passwordEncoder.encode(TokenHashUtils.generateOpaqueToken(48)));
        } else if (existingUser.getStatus() == AccountStatus.INVITED) {
            user = existingUser;
        } else {
            throw new ConflictException("An account or active invitation already exists for this email address");
        }
        user.setFullName(request.fullName().trim());
        user.setRoles(new HashSet<>(roles));
        User savedUser = userRepository.saveAndFlush(user);

        InvitationResponse response = createInvitationRecord(
                savedUser, roles, actor, clientIp, now, AuditAction.INVITATION_CREATED
        );
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InvitationResponse> list(InvitationStatus status, int page, int size) {
        int boundedSize = Math.max(1, Math.min(size, 100));
        PageRequest pageable = PageRequest.of(Math.max(0, page), boundedSize);
        Instant now = Instant.now();
        Page<UserInvitation> invitations;
        if (status == null) {
            invitations = invitationRepository.findAllByOrderByCreatedAtDesc(pageable);
        } else {
            invitations = switch (status) {
                case PENDING -> invitationRepository.findPending(now, pageable);
                case EXPIRED -> invitationRepository.findExpired(now, pageable);
                case ACCEPTED, REVOKED -> invitationRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
            };
        }
        return PageResponse.from(invitations.map(invitation -> toResponse(invitation, now)));
    }

    @Override
    @Transactional
    public InvitationResponse resend(Long invitationId, AuthenticatedUser actor, String clientIp) {
        UserInvitation previous = invitationRepository.findByIdForUpdate(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        Instant now = Instant.now();
        if (previous.getStatus() == InvitationStatus.ACCEPTED || previous.getStatus() == InvitationStatus.REVOKED) {
            throw new ConflictException("Accepted or revoked invitations cannot be resent");
        }
        if (previous.getUser().getStatus() != AccountStatus.INVITED) {
            throw new ConflictException("Invitation account is no longer awaiting activation");
        }

        previous.setStatus(InvitationStatus.REVOKED);
        previous.setRevokedAt(now);
        previous.setRevokedBy(findActor(actor));
        previous.setTokenHash(TokenHashUtils.sha256Hex(TokenHashUtils.generateOpaqueToken(TOKEN_BYTES)));
        invitationRepository.save(previous);
        emailService.cancelPendingInvitationEmails(previous.getId());

        Set<Role> roles = new HashSet<>(previous.getAssignedRoles());
        previous.getUser().setRoles(roles);
        userRepository.save(previous.getUser());
        return createInvitationRecord(
                previous.getUser(), roles, actor, clientIp, now, AuditAction.INVITATION_RESENT
        );
    }

    @Override
    @Transactional
    public void revoke(Long invitationId, AuthenticatedUser actor, String clientIp) {
        UserInvitation invitation = invitationRepository.findByIdForUpdate(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            throw new ConflictException("Accepted invitations cannot be revoked");
        }
        if (invitation.getStatus() == InvitationStatus.REVOKED) {
            throw new ConflictException("Invitation has already been revoked");
        }

        Instant now = Instant.now();
        invitation.setStatus(InvitationStatus.REVOKED);
        invitation.setRevokedAt(now);
        invitation.setRevokedBy(findActor(actor));
        invitation.setTokenHash(TokenHashUtils.sha256Hex(TokenHashUtils.generateOpaqueToken(TOKEN_BYTES)));
        invitationRepository.save(invitation);
        emailService.cancelPendingInvitationEmails(invitation.getId());
        audit(actor, AuditAction.INVITATION_REVOKED, invitation, "Revoked administrator invitation",
                clientIp, Map.of("email", invitation.getEmail()));
    }

    private InvitationResponse createInvitationRecord(
            User user,
            Set<Role> roles,
            AuthenticatedUser actor,
            String clientIp,
            Instant now,
            AuditAction action
    ) {
        String rawToken = TokenHashUtils.generateOpaqueToken(TOKEN_BYTES);
        UserInvitation invitation = new UserInvitation();
        invitation.setUser(user);
        invitation.setInvitedBy(findActor(actor));
        invitation.setEmail(user.getEmail());
        invitation.setFullName(user.getFullName());
        invitation.setTokenHash(TokenHashUtils.sha256Hex(rawToken));
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpiresAt(now.plusSeconds(appProperties.invitation().expirationHours() * 3600));
        invitation.setAssignedRoles(new HashSet<>(roles));
        invitation.setEmailDeliveryStatus(EmailDeliveryStatus.PENDING);
        UserInvitation saved = invitationRepository.saveAndFlush(invitation);

        audit(actor, action, saved, action == AuditAction.INVITATION_CREATED
                        ? "Created administrator invitation" : "Resent administrator invitation",
                clientIp, Map.of("email", saved.getEmail(), "roles", roleNames(roles)));
        sendInvitationEmail(saved, rawToken, roles);
        return toResponse(saved, now);
    }

    private void sendInvitationEmail(UserInvitation invitation, String rawToken, Set<Role> roles) {
        String frontendBase = appProperties.frontend().baseUrl().replaceAll("/+$", "");
        String acceptUrl = frontendBase + "/admin/accept-invitation?token="
                + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        long expiryHours = appProperties.invitation().expirationHours();
        String roleNames = String.join(", ", roleNames(roles));
        invitation.setEmailDeliveryStatus(EmailDeliveryStatus.PENDING);
        invitation.setEmailLastError(null);
        invitation.setEmailSentAt(null);
        emailService.sendTemplatedEmail(new EmailMessage(
                invitation.getEmail(),
                "You are invited to Ministry Administration",
                "email/user-invitation",
                Map.of(
                        "fullName", invitation.getFullName(),
                        "activationUrl", acceptUrl,
                        "brandName", "Ministry Administration",
                        "assignedRoles", roleNames,
                        "expiryHours", expiryHours,
                        "expiresAtFormatted", invitation.getExpiresAt().toString()
                ),
                NotificationType.ADMIN_INVITATION,
                null,
                invitation.getId(),
                "admin-invitation:" + invitation.getId() + ":" + invitation.getTokenHash()
        ));
        invitationRepository.save(invitation);
    }

    private Set<Role> resolveInviteRoles(Set<Long> roleIds) {
        Set<Role> roles = new HashSet<>(roleRepository.findAllByIdIn(roleIds));
        if (roles.size() != roleIds.size()) {
            throw new BadRequestException("One or more role IDs do not exist");
        }
        if (roles.isEmpty() || roles.stream().anyMatch(role -> SystemRole.SUPER_ADMIN.equals(role.getName()))) {
            throw new BadRequestException("Invitations must include roles and cannot grant SUPER_ADMIN");
        }
        return roles;
    }

    private User findActor(AuthenticatedUser actor) {
        if (actor == null) {
            return null;
        }
        return userRepository.findById(actor.getId()).orElse(null);
    }

    private InvitationResponse toResponse(UserInvitation invitation, Instant now) {
        return new InvitationResponse(
                invitation.getId(),
                invitation.getUser().getId(),
                invitation.getFullName(),
                invitation.getEmail(),
                invitation.resolveEffectiveStatus(now),
                roleNames(invitation.getAssignedRoles()),
                invitation.getExpiresAt(),
                invitation.getAcceptedAt(),
                invitation.getRevokedAt(),
                invitation.getEmailDeliveryStatus(),
                invitation.getEmailDeliveryAttempts(),
                invitation.getEmailLastError(),
                invitation.getEmailSentAt(),
                invitation.getCreatedAt()
        );
    }

    private Set<String> roleNames(Set<Role> roles) {
        return roles.stream().map(Role::getName).collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void audit(
            AuthenticatedUser actor,
            AuditAction action,
            UserInvitation target,
            String summary,
            String clientIp,
            Map<String, Object> details
    ) {
        auditLogService.record(
                actor == null ? null : actor.getId(),
                actor == null ? "SYSTEM" : actor.getUsername(),
                action,
                AuditTargetType.INVITATION,
                String.valueOf(target.getId()),
                summary,
                details,
                clientIp
        );
    }
}
