package com.angelseb.ventasinventarios.users.repository;

import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByRole(UserRole role);

    long countByRoleAndActiveTrue(UserRole role);

    boolean existsByIdAndActiveTrueAndSessionVersion(Long id, long sessionVersion);

    boolean existsByIdAndRoleAndActiveTrueAndSessionVersion(Long id, UserRole role, long sessionVersion);
}
