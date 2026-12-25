package com.bnmit.cafe.security;

import com.bnmit.cafe.model.UserAccount;
import com.bnmit.cafe.model.enums.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class CafeUserPrincipal implements UserDetails {

    private final Long userId;
    private final String email;
    private final String username;
    private final String passwordHash;
    private final String fullName;
    private final Role role;
    private final boolean enabled;
    private final boolean emailVerified;

    public CafeUserPrincipal(UserAccount account) {
        this.userId = account.getId();
        this.email = account.getEmail();
        this.username = account.getUsername();
        this.passwordHash = account.getPasswordHash();
        this.fullName = account.getFullName();
        this.role = account.getRole();
        this.enabled = account.isEnabled();
        this.emailVerified = account.isEmailVerified();
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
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
        return enabled;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
