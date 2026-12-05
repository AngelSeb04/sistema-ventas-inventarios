package com.angelseb.ventasinventarios.security;

import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.List;

public final class AuthenticatedUser implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final UserRole role;
    private final boolean enabled;
    private final long sessionVersion;
    private String passwordHash;

    AuthenticatedUser(User user) {
        id = user.getId();
        username = user.getUsername();
        role = user.getRole();
        enabled = user.isActive();
        sessionVersion = user.getSessionVersion();
        passwordHash = user.getPasswordHash();
    }

    public Long id() {
        return id;
    }

    public UserRole role() {
        return role;
    }

    public long sessionVersion() {
        return sessionVersion;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public List<SimpleGrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public void eraseCredentials() {
        passwordHash = null;
    }
}
