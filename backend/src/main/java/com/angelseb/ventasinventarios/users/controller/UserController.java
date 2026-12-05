package com.angelseb.ventasinventarios.users.controller;

import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import com.angelseb.ventasinventarios.users.dto.UserResponse;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import com.angelseb.ventasinventarios.users.service.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/users")
class UserController {

    private final UserService users;

    UserController(UserService users) {
        this.users = users;
    }

    @GetMapping
    UserService.UserPage list(@RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return users.list(page, size);
    }

    @GetMapping("/{id}")
    UserResponse get(@PathVariable @Positive Long id) {
        return users.get(id);
    }

    @PostMapping
    ResponseEntity<UserResponse> create(@AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody CreateUser request) {
        var user = users.create(actor, request.username(), request.password(), request.role());
        return ResponseEntity.created(URI.create("/api/users/" + user.id())).body(user);
    }

    @PutMapping("/{id}")
    UserResponse update(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable @Positive Long id,
            @Valid @RequestBody UpdateUser request) {
        return users.update(actor, id, request.username(), request.role());
    }

    @PatchMapping("/{id}/status")
    UserResponse setStatus(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable @Positive Long id,
            @Valid @RequestBody UpdateStatus request) {
        return users.setActive(actor, id, request.active());
    }

    record CreateUser(@NotBlank @Size(max = 60) String username, @NotBlank String password, @NotNull UserRole role) {
    }

    record UpdateUser(@NotBlank @Size(max = 60) String username, @NotNull UserRole role) {
    }

    record UpdateStatus(@NotNull Boolean active) {
    }
}
