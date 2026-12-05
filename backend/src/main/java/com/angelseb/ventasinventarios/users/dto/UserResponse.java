package com.angelseb.ventasinventarios.users.dto;

import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.entity.UserRole;

import java.time.Instant;

public record UserResponse(Long id, String username, UserRole role, boolean active, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole(), user.isActive(), user.getCreatedAt());
    }
}
