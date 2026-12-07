package com.angelseb.ventasinventarios.security;

import com.angelseb.ventasinventarios.common.error.ApiError;
import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.security.web.authentication.logout.LogoutFilter;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    private static final ApiError UNAUTHENTICATED = new ApiError("AUTHENTICATION_REQUIRED", "Inicia sesión para continuar.");

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder() {
            @Override
            protected boolean matchesNonNull(String password, String hash) {
                return PasswordPolicy.fitsBcrypt(password) && super.matchesNonNull(password, hash);
            }
        };
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UserRepository users, PasswordEncoder passwords,
            ObjectMapper json, Environment environment) {
        var provider = new DaoAuthenticationProvider(username -> users.findByUsername(User.normalizeUsername(username))
                .map(AuthenticatedUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales no válidas.")));
        provider.setPasswordEncoder(passwords);

        return http
                .authenticationProvider(provider)
                .requestCache(AbstractHttpConfigurer::disable)
                .csrf(csrf -> csrf.csrfTokenRepository(new HttpSessionCsrfTokenRepository()))
                .sessionManagement(session -> session.sessionFixation(fixation -> fixation.changeSessionId()))
                .addFilterBefore(new SessionAccountFilter(users), LogoutFilter.class)
                .authorizeHttpRequests(requests -> {
                    if (environment.acceptsProfiles(Profiles.of("api-docs"))) {
                        requests.requestMatchers(HttpMethod.GET, "/docs-login", "/docs-login.js").permitAll();
                    }
                    requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/health", "/api/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/categories", "/api/categories/*", "/api/products", "/api/products/*")
                                .hasAnyRole("ADMIN", "VENDEDOR")
                        .requestMatchers("/api/categories", "/api/categories/**", "/api/products", "/api/products/**")
                                .hasRole("ADMIN")
                        .requestMatchers("/api/inventory", "/api/inventory/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/sales").hasAnyRole("ADMIN", "VENDEDOR")
                        .requestMatchers(HttpMethod.GET, "/api/sales", "/api/sales/*",
                                "/api/dashboard/summary", "/api/dashboard/sales-trend", "/api/dashboard/recent-sales")
                                .hasAnyRole("ADMIN", "VENDEDOR")
                        .requestMatchers("/api/users", "/api/users/**", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml").hasRole("ADMIN")
                        .anyRequest().denyAll();
                })
                .formLogin(form -> form.loginPage("/api/auth/login").loginProcessingUrl("/api/auth/login")
                        .authenticationDetailsSource(request -> {
                            String contentType = request.getContentType();
                            if (request.getQueryString() != null || contentType == null
                                    || !MediaType.APPLICATION_FORM_URLENCODED_VALUE.equalsIgnoreCase(contentType.split(";", 2)[0].strip())) {
                                throw new BadCredentialsException("Credenciales no válidas.");
                            }
                            return new WebAuthenticationDetails(request);
                        })
                        .successHandler((request, response, authentication) -> write(json, response, 200,
                                AuthController.SessionIdentity.from((AuthenticatedUser) authentication.getPrincipal())))
                        .failureHandler((request, response, failure) -> write(json, response, 401,
                                new ApiError("INVALID_CREDENTIALS", "Usuario o contraseña incorrectos."))))
                .logout(logout -> logout.logoutUrl("/api/auth/logout").deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) -> {
                            if (authentication == null) {
                                write(json, response, 401, UNAUTHENTICATED);
                            } else {
                                write(json, response, 200, Map.of("status", "LOGGED_OUT"));
                            }
                        }))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) -> write(json, response, 401, UNAUTHENTICATED))
                        .accessDeniedHandler((request, response, failure) -> write(json, response, 403,
                                failure instanceof CsrfException
                                    ? new ApiError("INVALID_CSRF", "Obtén un token CSRF válido e inténtalo de nuevo.")
                                    : new ApiError("FORBIDDEN", "No tienes permiso para realizar esta operación."))))
                .build();
    }

    private static void write(ObjectMapper json, HttpServletResponse response, int status, Object payload)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        json.writeValue(response.getOutputStream(), payload);
    }
}
