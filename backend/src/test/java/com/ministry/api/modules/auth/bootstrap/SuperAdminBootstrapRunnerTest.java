package com.ministry.api.modules.auth.bootstrap;

import com.ministry.api.audit.AuditLogService;
import com.ministry.api.config.AppProperties;
import com.ministry.api.modules.roles.Role;
import com.ministry.api.modules.roles.RoleRepository;
import com.ministry.api.modules.roles.SystemRole;
import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.User;
import com.ministry.api.modules.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuperAdminBootstrapRunnerTest {

    private static final String EMAIL = "admin@example.com";
    private static final String PASSWORD = "StrongTest!Pass123";

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuditLogService auditLogService;

    @Test
    void createsEncodedSuperAdminOnceAndSkipsItOnSubsequentRuns() {
        Role role = new Role();
        role.setName(SystemRole.SUPER_ADMIN);
        when(userRepository.existsByRoleName(SystemRole.SUPER_ADMIN)).thenReturn(false, true);
        when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(false);
        when(roleRepository.findByNameIgnoreCase(SystemRole.SUPER_ADMIN)).thenReturn(Optional.of(role));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SuperAdminBootstrapRunner runner = runner(true, " Admin@Example.com ", PASSWORD);
        DefaultApplicationArguments args = new DefaultApplicationArguments(new String[0]);

        runner.run(args);
        runner.run(args);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(1)).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertThat(savedUser.getEmail()).isEqualTo(EMAIL);
        assertThat(savedUser.getFullName()).isEqualTo("Ministry Admin");
        assertThat(savedUser.getPasswordHash()).isEqualTo("encoded-password");
        assertThat(savedUser.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(savedUser.isProtectedAccount()).isTrue();
        assertThat(savedUser.getRoles()).containsExactly(role);
        verify(passwordEncoder, times(1)).encode(PASSWORD);
    }

    @Test
    void rejectsWeakConfiguredPasswordWithoutCreatingAnAccount() {
        when(userRepository.existsByRoleName(SystemRole.SUPER_ADMIN)).thenReturn(false);

        SuperAdminBootstrapRunner runner = runner(true, EMAIL, "weak");

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOOTSTRAP_SUPER_ADMIN_PASSWORD");

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void doesNotCreateDuplicateWhenConfiguredEmailAlreadyBelongsToAnotherAccount() {
        when(userRepository.existsByRoleName(SystemRole.SUPER_ADMIN)).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(true);

        SuperAdminBootstrapRunner runner = runner(true, EMAIL, PASSWORD);

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments(new String[0])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("email already exists");

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(any());
    }

    private SuperAdminBootstrapRunner runner(boolean enabled, String email, String password) {
        AppProperties.BootstrapProperties.SuperAdminProperties superAdminProperties =
                new AppProperties.BootstrapProperties.SuperAdminProperties(
                        enabled,
                        email,
                        password,
                        "  Ministry Admin  "
                );
        AppProperties properties = new AppProperties(
                null,
                null,
                null,
                null,
                null,
                new AppProperties.BootstrapProperties(superAdminProperties),
                null,
                null,
                null,
                null,
                null
        );
        return new SuperAdminBootstrapRunner(
                properties,
                userRepository,
                roleRepository,
                passwordEncoder,
                auditLogService
        );
    }
}
