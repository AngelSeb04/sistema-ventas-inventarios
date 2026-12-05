package com.angelseb.ventasinventarios.users.repository;

import com.angelseb.ventasinventarios.users.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
