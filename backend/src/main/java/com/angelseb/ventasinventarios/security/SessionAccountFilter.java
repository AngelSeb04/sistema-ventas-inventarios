package com.angelseb.ventasinventarios.security;

import com.angelseb.ventasinventarios.users.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

final class SessionAccountFilter extends OncePerRequestFilter {

    private final UserRepository users;
    private final SecurityContextLogoutHandler logout = new SecurityContextLogoutHandler();

    SessionAccountFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user
                && !users.existsByIdAndActiveTrueAndSessionVersion(user.id(), user.sessionVersion())) {
            logout.logout(request, response, authentication);
        }
        chain.doFilter(request, response);
    }
}
