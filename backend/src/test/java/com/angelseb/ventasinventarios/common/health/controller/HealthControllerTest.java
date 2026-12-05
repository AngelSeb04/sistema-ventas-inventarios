package com.angelseb.ventasinventarios.common.health.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.angelseb.ventasinventarios.security.SecurityConfig;
import com.angelseb.ventasinventarios.users.repository.UserRepository;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = HealthController.class, excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import(SecurityConfig.class)
class HealthControllerTest {

    @MockitoBean
    private UserRepository users;

    @Autowired
    private MockMvc mvc;

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void otherRoutesAreProtected() throws Exception {
        for (String route : new String[]{"/api/products", "/v3/api-docs", "/swagger-ui/index.html", "/error"}) {
            mvc.perform(get(route)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void stateChangingRequestsStillRequireCsrf() throws Exception {
        mvc.perform(post("/api/health")).andExpect(status().isForbidden());
        mvc.perform(post("/logout").with(csrf())).andExpect(status().isUnauthorized());
    }
}
