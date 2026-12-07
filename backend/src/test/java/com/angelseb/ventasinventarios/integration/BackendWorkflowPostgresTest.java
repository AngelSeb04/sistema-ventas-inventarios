package com.angelseb.ventasinventarios.integration;

import com.angelseb.ventasinventarios.testing.ApiBrowser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "persistence.tests", matches = "true")
@ActiveProfiles("api-docs")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"app.bootstrap-admin.enabled=true", "app.bootstrap-admin.password=synthetic-integration-fixture",
                "USER_LOCK_TIMEOUT_MS=150"})
class BackendWorkflowPostgresTest {

    private static final String PREFIX = "phase2-flow-" + UUID.randomUUID().toString().substring(0, 12) + "-";
    private static final String ADMIN = PREFIX + "admin";
    private static final String SELLER = PREFIX + "seller";
    private static final String PASSWORD = "synthetic-integration-fixture";

    @DynamicPropertySource
    static void testDatabase(DynamicPropertyRegistry properties) {
        int port = Integer.parseInt(System.getProperty("persistence.test.port", "5432"));
        String url = "jdbc:postgresql://127.0.0.1:" + port + "/ventas_inventarios_test";
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.flyway.url", () -> url);
        properties.add("spring.flyway.user", () -> "${spring.datasource.username}");
        properties.add("spring.flyway.password", () -> "${spring.datasource.password}");
        properties.add("app.bootstrap-admin.username", () -> ADMIN);
    }

    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder passwords;
    @Autowired private DataSource dataSource;

    @AfterEach
    void removeFixtures() {
        jdbc.update("delete from inventory_movements m using products p where p.id=m.product_id and starts_with(lower(p.sku), ?)", PREFIX);
        jdbc.update("delete from sale_items i using products p where p.id=i.product_id and starts_with(lower(p.sku), ?)", PREFIX);
        jdbc.update("delete from sales s using users u where u.id=s.user_id and u.username = ?", SELLER);
        jdbc.update("delete from products where starts_with(lower(sku), ?)", PREFIX);
        jdbc.update("delete from categories where name = ?", PREFIX + "category");
        jdbc.update("delete from users where username in (?, ?)", ADMIN, SELLER);
    }

    @Test
    void recordsAndAuditsASaleThroughRealHttpSessions() throws Exception {
        try (var admin = new ApiBrowser(port, json); var seller = new ApiBrowser(port, json)) {
            assertThat(admin.get("/api/health").statusCode()).isEqualTo(200);
            assertThat(admin.get("/docs-login").statusCode()).isEqualTo(200);
            assertThat(admin.get("/docs-login.js").body()).contains("/api/auth/csrf", "/api/auth/login");
            for (String path : List.of("/swagger-ui/index.html", "/v3/api-docs", "/v3/api-docs/swagger-config", "/v3/api-docs.yaml")) {
                assertThat(admin.get(path).statusCode()).as(path).isEqualTo(401);
            }
            String hash = jdbc.queryForObject("select password_hash from users where username = ? and role = 'ADMIN'",
                    String.class, ADMIN);
            assertThat(passwords.matches(PASSWORD, hash)).isTrue();
            var loginToken = admin.csrf();
            assertThat(body(admin.formLogin("/api/auth/login?unexpected=1", ADMIN, PASSWORD, loginToken), 401)
                    .get("code").asString()).isEqualTo("INVALID_CREDENTIALS");
            JsonNode adminIdentity = body(admin.formLogin(ADMIN, PASSWORD, loginToken), 200);
            assertThat(adminIdentity.get("role").asString()).isEqualTo("ADMIN");
            long adminId = adminIdentity.get("id").asLong();
            var adminToken = admin.csrf();
            verifySwagger(admin, adminToken);

            var categoryBody = Map.of("name", PREFIX + "category");
            assertThat(body(admin.send("POST", "/api/categories", categoryBody, null), 403)
                    .get("code").asString()).isEqualTo("INVALID_CSRF");
            long categoryId = body(admin.send("POST", "/api/categories", categoryBody, adminToken), 201).get("id").asLong();
            var product = body(admin.send("POST", "/api/products", Map.of("sku", PREFIX + "stock",
                    "name", "Workflow notebook", "categoryId", categoryId, "unitPrice", new BigDecimal("4.50"),
                    "minimumStock", 2), adminToken), 201);
            long productId = product.get("id").asLong();
            assertThat(product.get("stockQuantity").asInt()).isZero();

            var entry = body(admin.send("POST", "/api/inventory/entries",
                    Map.of("productId", productId, "quantity", 5, "reason", "Synthetic receipt"), adminToken), 201);
            assertThat(entry.get("quantityDelta").asInt()).isEqualTo(5);
            assertThat(entry.get("userId").asLong()).isEqualTo(adminId);
            var sellerBody = Map.of("username", SELLER, "password", PASSWORD, "role", "VENDEDOR");
            verifyAccountLockTimeout(admin, adminToken, sellerBody);
            long sellerId = body(admin.send("POST", "/api/users", sellerBody, adminToken), 201).get("id").asLong();
            assertThat(body(seller.formLogin(SELLER, PASSWORD, seller.csrf()), 200).get("role").asString()).isEqualTo("VENDEDOR");
            var sellerToken = seller.csrf();

            for (String path : List.of("/api/users", "/api/inventory/movements", "/swagger-ui/index.html",
                    "/v3/api-docs", "/v3/api-docs/swagger-config", "/v3/api-docs.yaml")) {
                assertThat(body(seller.get(path), 403).get("code").asString()).as(path).isEqualTo("FORBIDDEN");
            }
            var sale = body(seller.send("POST", "/api/sales",
                    Map.of("items", List.of(Map.of("productId", productId, "quantity", 3))), sellerToken), 201);
            long saleId = sale.get("id").asLong();
            long itemId = sale.get("items").get(0).get("id").asLong();
            assertThat(sale.get("totalAmount").asString()).isEqualTo("13.50");
            assertThat(sale.get("seller").get("id").asLong()).isEqualTo(sellerId);
            assertThat(body(admin.get("/api/inventory/stock?categoryId=" + categoryId + "&lowStock=true"), 200)
                    .get("items").get(0).get("stockQuantity").asInt()).isEqualTo(2);
            var movements = body(admin.get("/api/inventory/movements?productId=" + productId), 200);
            assertThat(movements.get("totalElements").asLong()).isEqualTo(2);
            var exit = movements.get("items").get(0);
            assertThat(exit.get("type").asString()).isEqualTo("SALE");
            assertThat(exit.get("quantityDelta").asInt()).isEqualTo(-3);
            assertThat(exit.get("userId").asLong()).isEqualTo(sellerId);
            assertThat(exit.get("saleItemId").asLong()).isEqualTo(itemId);

            assertThat(body(admin.get("/api/sales?sellerId=" + sellerId), 200).get("totalElements").asLong()).isEqualTo(1);
            assertThat(body(seller.get("/api/sales?sellerId=" + sellerId), 403).get("code").asString()).isEqualTo("FORBIDDEN");
            assertThat(body(seller.get("/api/sales"), 200).get("items").get(0).get("id").asLong()).isEqualTo(saleId);
            assertThat(body(seller.get("/api/sales/" + saleId), 200).get("items").get(0).get("unitPrice").asString()).isEqualTo("4.50");
            assertThat(body(seller.get("/api/dashboard/summary"), 200).get("totalAmount").asString()).isEqualTo("13.50");
            assertThat(body(admin.get("/api/dashboard/recent-sales"), 200).get(0).get("id").asLong()).isEqualTo(saleId);
            assertThat(body(seller.get("/api/dashboard/sales-trend"), 200).size()).isEqualTo(7);

            assertThat(body(seller.send("POST", "/api/auth/logout", null, sellerToken), 200).get("status").asString()).isEqualTo("LOGGED_OUT");
            assertThat(seller.get("/api/auth/me").statusCode()).isEqualTo(401);
            verifyLedger(productId, saleId, itemId, sellerId);
        }
    }

    private void verifySwagger(ApiBrowser admin, ApiBrowser.Csrf token) throws Exception {
        var html = admin.get("/swagger-ui/index.html", "text/html");
        assertThat(html.statusCode()).isEqualTo(200);
        assertThat(html.body()).contains("Swagger UI");
        var bundle = admin.get("/swagger-ui/swagger-ui-bundle.js", "*/*");
        assertThat(bundle.statusCode()).isEqualTo(200);
        assertThat(bundle.body()).contains("SwaggerUIBundle");
        assertThat(admin.get("/swagger-ui/swagger-initializer.js", "*/*").statusCode()).isEqualTo(200);
        assertThat(body(admin.get("/v3/api-docs/swagger-config"), 200).get("url").asString()).isEqualTo("/v3/api-docs");
        assertThat(admin.get("/v3/api-docs.yaml", "*/*").statusCode()).isEqualTo(200);
        var api = body(admin.get("/v3/api-docs"), 200);
        assertThat(api.get("tags").size()).isEqualTo(8);
        assertThat(api.at("/components/securitySchemes/sessionCookie/name").asString()).isEqualTo("JSESSIONID");
        assertThat(api.at("/components/securitySchemes/csrfHeader/name").asString()).isEqualTo(token.header());
        assertThat(api.at("/paths/~1api~1auth~1login/post/requestBody/content/application~1x-www-form-urlencoded").isMissingNode()).isFalse();
        assertThat(api.at("/components/schemas/SessionIdentity/properties/role").isMissingNode()).isFalse();
        var write = api.at("/paths/~1api~1sales/post");
        assertThat(write.at("/security/0/sessionCookie").isArray()).isTrue();
        assertThat(write.at("/security/0/csrfHeader").isArray()).isTrue();
        for (String code : List.of("201", "400", "401", "403", "404", "409", "503")) {
            assertThat(write.path("responses").has(code)).as(code).isTrue();
        }
        assertThat(api.at("/paths/~1api~1sales/get/responses/200/content/application~1json/schema/$ref")
                .asString()).contains("PageResponse");
    }

    private void verifyAccountLockTimeout(ApiBrowser admin, ApiBrowser.Csrf token, Map<String, String> sellerBody) throws Exception {
        try (var blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (var statement = blocker.createStatement()) {
                statement.execute("select pg_advisory_xact_lock(20261204, 1)");
                assertThat(body(admin.send("POST", "/api/users", sellerBody, token), 503).get("code").asString())
                        .isEqualTo("RESOURCE_BUSY");
            } finally {
                blocker.rollback();
            }
        }
        assertThat(jdbc.queryForObject("select count(*) from users where username = ?", Integer.class, SELLER)).isZero();
    }

    private void verifyLedger(long productId, long saleId, long itemId, long sellerId) {
        assertThat(jdbc.queryForObject("""
                select count(*) from sales s
                join sale_items i on i.sale_id = s.id
                join inventory_movements m on m.sale_item_id = i.id
                where s.id = ? and s.user_id = ? and s.total_amount = 13.50
                  and i.id = ? and i.product_id = ? and i.quantity = 3
                  and i.unit_price = 4.50 and i.line_total = s.total_amount
                  and m.product_id = i.product_id and m.user_id = s.user_id
                  and m.type = 'SALE' and m.quantity_delta = -i.quantity
                """, Integer.class, saleId, sellerId, itemId, productId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                select p.stock_quantity = sum(m.quantity_delta) and p.stock_quantity = 2
                from products p join inventory_movements m on m.product_id = p.id
                where p.id = ? group by p.id
                """, Boolean.class, productId)).isTrue();
    }

    private JsonNode body(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).as("HTTP %s", response.uri()).isEqualTo(status);
        return json.readTree(response.body());
    }
}
