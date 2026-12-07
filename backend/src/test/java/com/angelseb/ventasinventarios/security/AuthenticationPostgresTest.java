package com.angelseb.ventasinventarios.security;

import com.angelseb.ventasinventarios.testing.ApiBrowser;
import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import com.angelseb.ventasinventarios.users.repository.UserRepository;
import com.angelseb.ventasinventarios.users.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "persistence.tests", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.bootstrap-admin.enabled=false")
class AuthenticationPostgresTest {

    private static final String TEST_PASSWORD = "synthetic-test-password";

    @DynamicPropertySource
    static void useTestDatabase(DynamicPropertyRegistry properties) {
        int port = Integer.parseInt(System.getProperty("persistence.test.port", "5432"));
        String url = "jdbc:postgresql://127.0.0.1:" + port + "/ventas_inventarios_test";
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.flyway.url", () -> url);
        properties.add("spring.flyway.user", () -> "${spring.datasource.username}");
        properties.add("spring.flyway.password", () -> "${spring.datasource.password}");
    }

    @LocalServerPort private int port;
    @Autowired private UserRepository users;
    @Autowired private UserService userService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwords;
    @Autowired private ObjectMapper json;

    private final String prefix = "it-" + UUID.randomUUID().toString().substring(0, 12) + "-";

    @BeforeEach
    void verifyDatabaseIsolation() {
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("ventas_inventarios_test");
        assertThat(users.count()).isZero();
    }

    @AfterEach
    void deleteOnlyFixtureAccounts() {
        jdbc.update("delete from users where starts_with(username, ?)", prefix);
    }

    @Test
    void logsInWithRealCookiesRotatesSessionAndCsrfAndLogsOut() throws Exception {
        var account = account("seller", UserRole.VENDEDOR, true);
        try (var browser = new ApiBrowser(port, json)) {
            expectError(browser.get("/api/auth/me"), 401, "AUTHENTICATION_REQUIRED");
            expectError(browser.formLogin(account.getUsername(), TEST_PASSWORD, null), 403, "INVALID_CSRF");

            var initial = browser.csrf();
            String anonymousSession = browser.sessionId();
            var login = browser.formLogin(account.getUsername(), TEST_PASSWORD, initial);
            assertThat(login.statusCode()).isEqualTo(200);
            assertThat(login.headers().firstValue("Location")).isEmpty();
            assertThat(login.headers().allValues("Set-Cookie")).anySatisfy(cookie ->
                    assertThat(cookie).contains("JSESSIONID=", "HttpOnly", "SameSite=Lax"));
            assertThat(browser.sessionId()).isNotEqualTo(anonymousSession);
            assertThat(json.readTree(login.body()).get("role").asString()).isEqualTo("VENDEDOR");
            assertNoSecret(login);
            var me = browser.get("/api/auth/me");
            assertThat(me.statusCode()).isEqualTo(200);
            assertThat(json.readTree(me.body()).get("id").asLong()).isEqualTo(account.getId());
            assertNoSecret(me);

            expectError(browser.send("POST", "/api/auth/logout", null, null), 403, "INVALID_CSRF");
            expectError(browser.send("POST", "/api/auth/logout", null, initial), 403, "INVALID_CSRF");
            var loggedInToken = browser.csrf();
            var logout = browser.send("POST", "/api/auth/logout", null, loggedInToken);
            assertThat(logout.statusCode()).isEqualTo(200);
            assertThat(json.readTree(logout.body()).get("status").asString()).isEqualTo("LOGGED_OUT");
            expectError(browser.get("/api/auth/me"), 401, "AUTHENTICATION_REQUIRED");
            expectError(browser.formLogin(account.getUsername(), TEST_PASSWORD, loggedInToken), 403, "INVALID_CSRF");
            assertThat(browser.formLogin(account.getUsername(), TEST_PASSWORD, browser.csrf()).statusCode()).isEqualTo(200);
        }
    }

    @Test
    void badCredentialsDisabledAndMissingAccountsReturnTheSameError() throws Exception {
        var active = account("active", UserRole.VENDEDOR, true);
        var disabled = account("disabled", UserRole.VENDEDOR, false);
        try (var browser = new ApiBrowser(port, json)) {
            var token = browser.csrf();
            var wrong = browser.formLogin(active.getUsername(), "not-the-password", token);
            var inactive = browser.formLogin(disabled.getUsername(), TEST_PASSWORD, token);
            var missing = browser.formLogin(prefix + "missing", TEST_PASSWORD, token);
            expectError(wrong, 401, "INVALID_CREDENTIALS");
            assertThat(inactive.statusCode()).isEqualTo(401);
            assertThat(missing.statusCode()).isEqualTo(401);
            assertThat(wrong.body()).isEqualTo(inactive.body()).isEqualTo(missing.body());

            String limit = "a".repeat(72);
            var bounded = users.save(new User(prefix + "bounded", passwords.encode(limit), UserRole.VENDEDOR, Instant.now()));
            expectError(browser.formLogin(bounded.getUsername(), limit + "b", token), 401, "INVALID_CREDENTIALS");
        }
    }

    @Test
    void adminManagesUsersWithValidationAndBcryptWhileSellerHasNoAccess() throws Exception {
        var admin = account("admin", UserRole.ADMIN, true);
        try (var adminBrowser = login(admin); var sellerBrowser = new ApiBrowser(port, json)) {
            var token = adminBrowser.csrf();
            String username = prefix + "created";
            var input = Map.of("username", " " + username.toUpperCase(java.util.Locale.ROOT) + " ",
                    "password", TEST_PASSWORD, "role", "VENDEDOR");
            var created = adminBrowser.send("POST", "/api/users", input, token);
            assertThat(created.statusCode()).isEqualTo(201);
            assertNoSecret(created);
            var createdBody = json.readTree(created.body());
            long id = createdBody.get("id").asLong();
            String path = "/api/users/" + id;
            assertThat(created.headers().firstValue("Location")).contains(path);
            assertThat(createdBody.get("username").asString()).isEqualTo(username);
            assertThat(users.findById(id).orElseThrow().getPasswordHash()).satisfies(hash -> {
                assertThat(hash).startsWith("$2");
                assertThat(passwords.matches(TEST_PASSWORD, hash)).isTrue();
            });
            var listed = adminBrowser.get("/api/users?page=0&size=10");
            assertThat(listed.statusCode()).isEqualTo(200);
            assertThat(json.readTree(listed.body()).get("totalElements").asLong()).isEqualTo(2);
            assertNoSecret(listed);
            assertThat(adminBrowser.get(path).statusCode()).isEqualTo(200);
            assertNoSecret(adminBrowser.get(path));
            expectError(adminBrowser.get("/api/users/900000000"), 404, "USER_NOT_FOUND");
            expectError(adminBrowser.send("POST", "/api/users", input, token), 409, "USERNAME_TAKEN");
            expectError(adminBrowser.send("POST", "/api/users", Map.of("username", prefix + "short",
                    "password", "short", "role", "VENDEDOR"), token), 400, "INVALID_PASSWORD");
            expectError(adminBrowser.send("POST", "/api/users", Map.of("username", prefix + "invalid",
                    "password", TEST_PASSWORD, "role", "OTHER"), token), 400, "INVALID_REQUEST");
            assertThat(sellerBrowser.formLogin(username, TEST_PASSWORD, sellerBrowser.csrf()).statusCode()).isEqualTo(200);
            expectError(sellerBrowser.get("/api/users"), 403, "FORBIDDEN");
            expectError(sellerBrowser.send("POST", "/api/users", input, sellerBrowser.csrf()), 403, "FORBIDDEN");
            expectError(sellerBrowser.get("/v3/api-docs"), 403, "FORBIDDEN");
            assertThat(adminBrowser.get("/v3/api-docs").statusCode()).isEqualTo(404);
            assertThat(adminBrowser.get("/swagger-ui/index.html", "text/html").statusCode()).isEqualTo(404);
            var updated = adminBrowser.send("PUT", path, Map.of("username", prefix + "renamed", "role", "ADMIN"), token);
            assertThat(updated.statusCode()).isEqualTo(200);
            assertNoSecret(updated);
            assertThat(json.readTree(updated.body()).get("role").asString()).isEqualTo("ADMIN");
            expectError(sellerBrowser.get("/api/auth/me"), 401, "AUTHENTICATION_REQUIRED");
        }
    }

    @Test
    void deactivationAndRoleChangesInvalidateAllPreviouslyIssuedSessions() throws Exception {
        var admin = account("admin", UserRole.ADMIN, true);
        var seller = account("seller", UserRole.VENDEDOR, true);
        try (var adminBrowser = login(admin); var first = login(seller); var second = login(seller)) {
            var token = adminBrowser.csrf();
            String path = "/api/users/" + seller.getId();
            assertThat(adminBrowser.send("PATCH", path + "/status", Map.of("active", false), token).statusCode()).isEqualTo(200);
            expectError(first.get("/api/auth/me"), 401, "AUTHENTICATION_REQUIRED");
            assertThat(adminBrowser.send("PATCH", path + "/status", Map.of("active", true), token).statusCode()).isEqualTo(200);
            expectError(second.get("/api/auth/me"), 401, "AUTHENTICATION_REQUIRED");
            try (var restarted = login(seller)) {
                assertThat(adminBrowser.send("PUT", path, Map.of("username", seller.getUsername(), "role", "ADMIN"), token)
                        .statusCode()).isEqualTo(200);
                expectError(restarted.get("/api/auth/me"), 401, "AUTHENTICATION_REQUIRED");
            }
        }
    }

    @Test
    void lastActiveAdminCannotBeDemotedOrDisabled() throws Exception {
        var admin = account("last", UserRole.ADMIN, true);
        account("inactive-admin", UserRole.ADMIN, false);
        try (var browser = login(admin)) {
            var token = browser.csrf();
            String path = "/api/users/" + admin.getId();
            expectError(browser.send("PATCH", path + "/status", Map.of("active", false), token), 409, "LAST_ACTIVE_ADMIN");
            expectError(browser.send("PUT", path, Map.of("username", admin.getUsername(), "role", "VENDEDOR"), token),
                    409, "LAST_ACTIVE_ADMIN");
            assertThat(browser.get("/api/auth/me").statusCode()).isEqualTo(200);
        }
    }

    @Test
    void simultaneousAdminChangesLeaveAnActiveAdmin() throws Exception {
        var first = account("first", UserRole.ADMIN, true);
        var second = account("second", UserRole.ADMIN, true);
        try (var firstBrowser = login(first); var secondBrowser = login(second);
                var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var firstToken = firstBrowser.csrf();
            var secondToken = secondBrowser.csrf();
            var start = new CyclicBarrier(2);
            var deactivate = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return firstBrowser.send("PATCH", "/api/users/" + first.getId() + "/status", Map.of("active", false), firstToken);
            });
            var demote = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return secondBrowser.send("PUT", "/api/users/" + second.getId(),
                        Map.of("username", second.getUsername(), "role", "VENDEDOR"), secondToken);
            });
            var responses = java.util.List.of(deactivate.get(15, TimeUnit.SECONDS), demote.get(15, TimeUnit.SECONDS));
            assertThat(responses).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(200, 409);
            expectError(responses.stream().filter(response -> response.statusCode() == 409).findFirst().orElseThrow(),
                    409, "LAST_ACTIVE_ADMIN");
            assertThat(users.countByRoleAndActiveTrue(UserRole.ADMIN)).isEqualTo(1);
        }
    }

    @Test
    void bootstrapDoesNotOverwriteOccupiedNamesOrCreateAnotherAdmin() {
        var occupied = account("occupied", UserRole.VENDEDOR, false);
        String occupiedHash = occupied.getPasswordHash();
        assertThat(userService.bootstrapAdmin(occupied.getUsername(), TEST_PASSWORD)).isFalse();
        var existing = users.findById(occupied.getId()).orElseThrow();
        assertThat(existing.getRole()).isEqualTo(UserRole.VENDEDOR);
        assertThat(existing.isActive()).isFalse();
        assertThat(existing.getPasswordHash()).isEqualTo(occupiedHash);

        String username = prefix + "bootstrap";
        assertThat(userService.bootstrapAdmin(username, TEST_PASSWORD)).isTrue();
        var bootstrapped = users.findByUsername(username).orElseThrow();
        assertThat(passwords.matches(TEST_PASSWORD, bootstrapped.getPasswordHash())).isTrue();
        bootstrapped.setActive(false);
        users.save(bootstrapped);
        assertThat(userService.bootstrapAdmin(prefix + "second", TEST_PASSWORD)).isFalse();
        assertThat(userService.bootstrapAdmin(username, "different-password")).isFalse();
        assertThat(users.findByUsername(username).orElseThrow().getPasswordHash()).isEqualTo(bootstrapped.getPasswordHash());
        assertThat(users.findByUsername(prefix + "second")).isEmpty();
    }

    private User account(String suffix, UserRole role, boolean active) {
        var account = new User(prefix + suffix, passwords.encode(TEST_PASSWORD), role, Instant.now());
        account.setActive(active);
        return users.save(account);
    }

    private ApiBrowser login(User account) throws Exception {
        var browser = new ApiBrowser(port, json);
        assertThat(browser.formLogin(account.getUsername(), TEST_PASSWORD, browser.csrf()).statusCode()).isEqualTo(200);
        return browser;
    }

    private void expectError(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(type ->
                assertThat(type).startsWith("application/json"));
        assertThat(response.headers().firstValue("Location")).isEmpty();
        assertThat(json.readTree(response.body()).get("code").asString()).isEqualTo(code);
    }

    private static void assertNoSecret(HttpResponse<String> response) {
        assertThat(response.body()).doesNotContain(TEST_PASSWORD, "\"password\"", "passwordHash", "sessionVersion", "$2a$", "$2b$");
    }
}
