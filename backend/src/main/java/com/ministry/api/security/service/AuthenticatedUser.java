package com.ministry.api.security.service;

import com.ministry.api.modules.users.AccountStatus;
import com.ministry.api.modules.users.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class AuthenticatedUser implements UserDetails {

    private final Long id;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final AccountStatus status;
    private final Set<String> roles;
    private final Set<String> permissions;
    private final Instant emailVerifiedAt;
    private final Instant lastLoginAt;
    private final long tokenVersion;
    private final List<GrantedAuthority> authorities;

    public AuthenticatedUser(User user) {
        this.id = user.getId();
        this.email = user.getEmail();
        this.fullName = user.getFullName();
        this.passwordHash = user.getPasswordHash();
        this.status = user.getStatus();
        this.roles = user.getRoleNames();
        this.permissions = user.getEffectivePermissionCodes();
        this.emailVerifiedAt = user.getEmailVerifiedAt();
        this.lastLoginAt = user.getLastLoginAt();
        this.tokenVersion = user.getTokenVersion();

        List<GrantedAuthority> grantedAuthorities = new ArrayList<>();
        this.roles.forEach(roleName -> grantedAuthorities.add(new SimpleGrantedAuthority("ROLE_" + roleName)));
        this.permissions.forEach(code -> grantedAuthorities.add(new SimpleGrantedAuthority(code)));
        this.authorities = Collections.unmodifiableList(grantedAuthorities);
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Set<String> getRoles() {
        return roles;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public Instant getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public long getTokenVersion() {
        return tokenVersion;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return status != AccountStatus.SUSPENDED && status != AccountStatus.DEACTIVATED;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status == AccountStatus.ACTIVE;
    }
}
