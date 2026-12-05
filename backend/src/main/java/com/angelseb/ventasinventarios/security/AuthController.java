package com.angelseb.ventasinventarios.security;

import com.angelseb.ventasinventarios.users.entity.UserRole;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    @GetMapping("/csrf")
    ResponseEntity<CsrfResponse> csrf(CsrfToken csrf) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new CsrfResponse(csrf.getHeaderName(), csrf.getToken()));
    }

    @GetMapping("/me")
    ResponseEntity<SessionIdentity> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(SessionIdentity.from(user));
    }

    record CsrfResponse(String headerName, String token) {
    }

    record SessionIdentity(Long id, String username, UserRole role) {
        static SessionIdentity from(AuthenticatedUser user) {
            return new SessionIdentity(user.id(), user.getUsername(), user.role());
        }
    }
}
