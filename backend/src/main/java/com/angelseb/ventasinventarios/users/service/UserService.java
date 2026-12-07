package com.angelseb.ventasinventarios.users.service;

import com.angelseb.ventasinventarios.common.error.ApiException;
import com.angelseb.ventasinventarios.common.persistence.PostgresLockTimeout;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import com.angelseb.ventasinventarios.security.PasswordPolicy;
import com.angelseb.ventasinventarios.users.dto.UserResponse;
import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import com.angelseb.ventasinventarios.users.repository.UserRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;
    private final PostgresLockTimeout lockTimeout;
    private final long lockTimeoutMs;

    public UserService(UserRepository users, PasswordEncoder passwords, JdbcTemplate jdbc,
            PostgresLockTimeout lockTimeout, @Value("${USER_LOCK_TIMEOUT_MS:5000}") long lockTimeoutMs) {
        this.users = users;
        this.passwords = passwords;
        this.jdbc = jdbc;
        this.lockTimeout = lockTimeout;
        this.lockTimeoutMs = lockTimeoutMs;
    }

    @Transactional(readOnly = true)
    public UserPage list(int page, int size) {
        var result = users.findAll(PageRequest.of(page, size, Sort.by("id"))).map(UserResponse::from);
        return new UserPage(result.getContent(), page, size, result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(find(id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserResponse create(AuthenticatedUser actor, String username, String password, UserRole role) {
        String normalized = validatedUsername(username);
        PasswordPolicy.validate(password);
        String hash = passwords.encode(password);
        lockUserWrites();
        requireCurrentAdmin(actor);
        checkUsernameAvailable(normalized, null);
        return UserResponse.from(users.save(new User(normalized, hash, role, Instant.now())));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserResponse update(AuthenticatedUser actor, Long id, String username, UserRole role) {
        String normalized = validatedUsername(username);
        lockUserWrites();
        requireCurrentAdmin(actor);
        User user = find(id);
        checkUsernameAvailable(normalized, id);
        if (role != UserRole.ADMIN) {
            checkActiveAdminCanBeRemoved(user);
        }
        user.updateIdentity(normalized, role);
        return UserResponse.from(user);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public UserResponse setActive(AuthenticatedUser actor, Long id, boolean active) {
        lockUserWrites();
        requireCurrentAdmin(actor);
        User user = find(id);
        if (!active) {
            checkActiveAdminCanBeRemoved(user);
        }
        user.setActive(active);
        return UserResponse.from(user);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean bootstrapAdmin(String username, String password) {
        lockUserWrites();
        if (users.existsByRole(UserRole.ADMIN)) {
            return false;
        }
        String normalized = validatedUsername(username);
        if (users.existsByUsername(normalized)) {
            return false;
        }
        PasswordPolicy.validate(password);
        users.save(new User(normalized, passwords.encode(password), UserRole.ADMIN, Instant.now()));
        return true;
    }

    private void lockUserWrites() {
        // One transaction-scoped lock covers account writes, including first-admin creation.
        lockTimeout.apply(lockTimeoutMs);
        jdbc.execute("select pg_advisory_xact_lock(20261204, 1)");
    }

    private void requireCurrentAdmin(AuthenticatedUser actor) {
        if (!users.existsByIdAndRoleAndActiveTrueAndSessionVersion(actor.id(), UserRole.ADMIN, actor.sessionVersion())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "AUTHENTICATION_REQUIRED", "Inicia sesión para continuar.");
        }
    }

    private void checkActiveAdminCanBeRemoved(User user) {
        if (user.isActive() && user.getRole() == UserRole.ADMIN && users.countByRoleAndActiveTrue(UserRole.ADMIN) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_ACTIVE_ADMIN", "Debe quedar al menos un administrador activo.");
        }
    }

    private void checkUsernameAvailable(String username, Long currentId) {
        users.findByUsername(username).ifPresent(existing -> {
            if (!Objects.equals(existing.getId(), currentId)) {
                throw new ApiException(HttpStatus.CONFLICT, "USERNAME_TAKEN", "El nombre de usuario ya está en uso.");
            }
        });
    }

    private User find(Long id) {
        return users.findById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "No se encontró el usuario."));
    }

    private static String validatedUsername(String username) {
        String normalized = User.normalizeUsername(username);
        if (normalized.isBlank() || normalized.length() > 60
                || normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_USERNAME", "El nombre de usuario no es válido.");
        }
        return normalized;
    }

    public record UserPage(List<UserResponse> items, int page, int size, long totalElements) {
    }
}
