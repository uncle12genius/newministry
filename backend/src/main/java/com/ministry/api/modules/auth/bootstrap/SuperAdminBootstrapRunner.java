package com.ministry.api.modules.auth.bootstrap;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.roles.Role;
import com.ministry.api.modules.roles.RoleRepository;
import com.ministry.api.modules.roles.SystemRole;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.User;
import com.ministry.api.modules.users.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class SuperAdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrapRunner.class);
    private static final Pattern STRONG_PASSWORD_PATTERN =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,128}$");

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public SuperAdminBootstrapRunner(
            AppProperties appProperties,
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService
    ) {
        this.appProperties = appProperties;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.BootstrapProperties.SuperAdminProperties bootstrap =
                appProperties.bootstrap().superAdmin();

        if (!bootstrap.enabled()) {
            log.debug("Super Admin bootstrap is disabled");
            return;
        }

        if (userRepository.existsByRoleName(SystemRole.SUPER_ADMIN)) {
            log.debug("Initial Super Admin already exists; skipping bootstrap");
            return;
        }

        if (!StringUtils.hasText(bootstrap.email()) || !StringUtils.hasText(bootstrap.password())) {
            log.warn("No Super Admin exists yet. Set BOOTSTRAP_SUPER_ADMIN_EMAIL and BOOTSTRAP_SUPER_ADMIN_PASSWORD to create the initial Super Admin.");
            return;
        }

        if (!STRONG_PASSWORD_PATTERN.matcher(bootstrap.password()).matches()) {
            throw new IllegalStateException(
                    "BOOTSTRAP_SUPER_ADMIN_PASSWORD must be 12-128 characters and include uppercase, lowercase, numeric, and special characters"
            );
        }

        String normalizedEmail = bootstrap.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalStateException("Cannot bootstrap Super Admin: email already exists");
        }

        Role superAdminRole = roleRepository.findByNameIgnoreCase(SystemRole.SUPER_ADMIN)
                .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN seed record is missing"));

        User superAdmin = new User();
        superAdmin.setEmail(normalizedEmail);
        superAdmin.setFullName(bootstrap.fullName().trim());
        superAdmin.setPasswordHash(passwordEncoder.encode(bootstrap.password()));
        superAdmin.setStatus(AccountStatus.ACTIVE);
        superAdmin.setProtectedAccount(true);
        superAdmin.setRoles(Set.of(superAdminRole));
        superAdmin.setEmailVerifiedAt(Instant.now());

        User saved = userRepository.save(superAdmin);
        auditLogService.record(
                saved.getId(),
                "SYSTEM",
                AuditAction.SUPER_ADMIN_BOOTSTRAPPED,
                AuditTargetType.USER,
                String.valueOf(saved.getId()),
                "Bootstrapped initial protected Super Admin account",
                Map.of("email", normalizedEmail),
                null
        );
        log.info("Bootstrapped initial Super Admin account for {}", normalizedEmail);
    }
}
