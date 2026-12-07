package com.angelseb.ventasinventarios.common.openapi;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@Profile("api-docs")
@RestController
class DocsLoginController {

    @GetMapping("/docs-login")
    ResponseEntity<Resource> login() {
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).cacheControl(CacheControl.noStore())
                .header("Content-Security-Policy",
                        "default-src 'none'; script-src 'self'; connect-src 'self'; form-action 'none'; base-uri 'none'; frame-ancestors 'none'")
                .body(new ClassPathResource("swagger-login/index.html"));
    }

    @GetMapping("/docs-login.js")
    ResponseEntity<Resource> script() {
        return ResponseEntity.ok().contentType(MediaType.valueOf("text/javascript")).cacheControl(CacheControl.noStore())
                .body(new ClassPathResource("swagger-login/login.js"));
    }
}
