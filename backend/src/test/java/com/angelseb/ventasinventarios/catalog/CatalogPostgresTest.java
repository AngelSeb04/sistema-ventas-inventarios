package com.angelseb.ventasinventarios.catalog;

import com.angelseb.ventasinventarios.testing.ApiBrowser;
import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import com.angelseb.ventasinventarios.users.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "persistence.tests", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.bootstrap-admin.enabled=false")
class CatalogPostgresTest {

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
    @Autowired private PasswordEncoder passwords;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;

    private final String prefix = "cat-" + UUID.randomUUID().toString().substring(0, 8) + "-";

    @AfterEach
    void removeOnlyFixtures() {
        jdbc.update("delete from products where starts_with(lower(sku), ?)", prefix);
        jdbc.update("delete from categories where starts_with(lower(name), ?)", prefix);
        jdbc.update("delete from users where starts_with(username, ?)", prefix);
    }

    @Test
    void createsRenamesSearchesAndTogglesCategories() throws Exception {
        try (var admin = login(UserRole.ADMIN)) {
            var token = admin.csrf();
            long id = createCategory(admin, token, "Original");
            String path = "/api/categories/" + id;
            var renamed = body(admin.send("PUT", path, Map.of("name", "  " + prefix + "Renamed  "), token), 200);
            assertThat(renamed.get("name").asString()).isEqualTo(prefix + "Renamed");
            var duplicate = admin.send("POST", "/api/categories", Map.of("name", prefix + "RENAMED"), token);
            expectError(duplicate, 409, "CATEGORY_NAME_TAKEN");
            long other = createCategory(admin, token, "Other");
            expectError(admin.send("PUT", "/api/categories/" + other, Map.of("name", prefix + "RENAMED"), token),
                    409, "CATEGORY_NAME_TAKEN");
            assertThat(body(admin.get("/api/categories?search=" + prefix + "REN&active=true"), 200)
                    .get("totalElements").asLong()).isEqualTo(1);
            body(admin.send("PATCH", path + "/status", Map.of("active", false), token), 200);
            assertThat(body(admin.get(path), 200).get("active").asBoolean()).isFalse();
            assertThat(body(admin.send("PATCH", path + "/status", Map.of("active", true), token), 200)
                    .get("active").asBoolean()).isTrue();
        }
    }

    @Test
    void createsEditsAndValidatesProductsWithStockInitiallyZero() throws Exception {
        try (var admin = login(UserRole.ADMIN)) {
            var token = admin.csrf();
            long category = createCategory(admin, token, "Main");
            var created = admin.send("POST", "/api/products", Map.of("sku", "  " + prefix + "first  ",
                    "name", "Example", "categoryId", category, "unitPrice", "12.5", "minimumStock", 2), token);
            var product = body(created, 201);
            String path = "/api/products/" + product.get("id").asLong();
            assertThat(created.headers().firstValue("Location")).contains(path);
            assertThat(product.get("sku").asString()).isEqualTo((prefix + "first").toUpperCase(Locale.ROOT));
            assertThat(product.get("unitPrice").asString()).isEqualTo("12.50");
            assertThat(product.get("stockQuantity").asInt()).isZero();
            var update = Map.of("name", "Edited", "categoryId", category, "unitPrice", "10.20", "minimumStock", 1);
            assertThat(body(admin.send("PUT", path, update, token), 200).get("name").asString()).isEqualTo("Edited");
            expectError(admin.send("POST", "/api/products", Map.of("sku", prefix + "FIRST", "name", "Other",
                    "categoryId", category, "unitPrice", 1, "minimumStock", 0), token), 409, "SKU_TAKEN");
            for (String price : List.of("0", "-1", "0.001", "100000000000000000.00")) {
                body(admin.send("PUT", path, Map.of("name", "Edited", "categoryId", category,
                        "unitPrice", price, "minimumStock", 1), token), 400);
            }
            body(admin.send("PUT", path, Map.of("name", " ", "categoryId", category, "unitPrice", 1, "minimumStock", -1), token), 400);
            body(admin.send("PUT", path, Map.of("name", "Edited", "categoryId", category, "unitPrice", 1,
                    "minimumStock", 1, "stockQuantity", 500), token), 400);
            body(admin.send("POST", "/api/products", Map.of("sku", prefix + "with-stock", "name", "Invalid",
                    "categoryId", category, "unitPrice", 1, "minimumStock", 1, "stockQuantity", 500), token), 400);
            body(admin.send("PUT", path, Map.of("name", "Edited", "categoryId", category, "unitPrice", 1,
                    "minimumStock", 1, "sku", prefix + "replacement"), token), 400);
            assertThat(body(admin.get(path), 200).get("stockQuantity").asInt()).isZero();
        }
    }

    @Test
    void enforcesCategoryAndProductStateTransitions() throws Exception {
        try (var admin = login(UserRole.ADMIN)) {
            var token = admin.csrf();
            long category = createCategory(admin, token, "Main");
            long target = createCategory(admin, token, "Target");
            long product = createProduct(admin, token, "first", "Example", category);
            String categoryStatus = "/api/categories/" + category + "/status";
            String productPath = "/api/products/" + product;
            expectError(admin.send("PATCH", categoryStatus, Map.of("active", false), token), 409, "CATEGORY_HAS_ACTIVE_PRODUCTS");
            body(admin.send("PATCH", "/api/categories/" + target + "/status", Map.of("active", false), token), 200);
            expectError(admin.send("PUT", productPath, Map.of("name", "Example", "categoryId", target,
                    "unitPrice", "2.50", "minimumStock", 0), token), 409, "CATEGORY_INACTIVE");
            body(admin.send("PATCH", productPath + "/status", Map.of("active", false), token), 200);
            body(admin.send("PATCH", categoryStatus, Map.of("active", false), token), 200);
            expectError(admin.send("PATCH", productPath + "/status", Map.of("active", true), token), 409, "CATEGORY_INACTIVE");
            expectError(admin.send("POST", "/api/products", Map.of("sku", prefix + "new", "name", "Example",
                    "categoryId", category, "unitPrice", 1, "minimumStock", 0), token), 409, "CATEGORY_INACTIVE");
            body(admin.send("PATCH", categoryStatus, Map.of("active", true), token), 200);
            assertThat(body(admin.send("PATCH", productPath + "/status", Map.of("active", true), token), 200)
                    .get("active").asBoolean()).isTrue();
        }
    }

    @Test
    void filtersPaginatesAndLimitsSellerVisibility() throws Exception {
        try (var admin = login(UserRole.ADMIN); var seller = login(UserRole.VENDEDOR); var guest = new ApiBrowser(port, json)) {
            var token = admin.csrf();
            long category = createCategory(admin, token, "Visible");
            long hiddenCategory = createCategory(admin, token, "Hidden");
            long alpha = createProduct(admin, token, "sku-alpha", "Alpha", category);
            long zeta = createProduct(admin, token, "sku-zeta", "Zeta", category);
            long hidden = createProduct(admin, token, "sku-hidden", "Hidden", hiddenCategory);
            body(admin.send("PATCH", "/api/products/" + hidden + "/status", Map.of("active", false), token), 200);
            body(admin.send("PATCH", "/api/categories/" + hiddenCategory + "/status", Map.of("active", false), token), 200);
            jdbc.update("update products set stock_quantity = 3 where id = ?", zeta);

            String filter = "/api/products?search=" + prefix + "SKU&categoryId=" + category + "&size=1&sort=name,desc";
            var first = body(seller.get(filter), 200);
            assertThat(first.get("totalElements").asInt()).isEqualTo(2);
            assertThat(first.get("items").get(0).get("id").asLong()).isEqualTo(zeta);
            assertThat(body(seller.get(filter + "&page=1"), 200).get("items").get(0).get("id").asLong()).isEqualTo(alpha);
            var low = body(seller.get("/api/products?lowStock=true&categoryId=" + category), 200);
            assertThat(low.get("totalElements").asInt()).isEqualTo(1);
            assertThat(low.get("items").get(0).get("lowStock").asBoolean()).isTrue();
            assertThat(body(seller.get("/api/products?search=alPHA&categoryId=" + category), 200)
                    .get("totalElements").asInt()).isEqualTo(1);
            assertThat(body(seller.get("/api/products?active=false&search=" + prefix), 200).get("totalElements").asInt()).isZero();
            assertThat(body(admin.get("/api/products?active=false&search=" + prefix), 200).get("totalElements").asInt()).isEqualTo(1);
            assertThat(body(seller.get("/api/categories?search=" + prefix), 200).get("totalElements").asInt()).isEqualTo(1);
            assertThat(body(admin.get("/api/categories?active=false&search=" + prefix), 200).get("totalElements").asInt()).isEqualTo(1);
            expectError(seller.get("/api/products/" + hidden), 404, "PRODUCT_NOT_FOUND");
            expectError(seller.get("/api/categories/" + hiddenCategory), 404, "CATEGORY_NOT_FOUND");
            expectError(guest.get("/api/products"), 401, "AUTHENTICATION_REQUIRED");
            expectError(seller.send("POST", "/api/categories", Map.of("name", prefix + "blocked"), seller.csrf()), 403, "FORBIDDEN");
            expectError(seller.send("PATCH", "/api/products/" + alpha + "/status", Map.of("active", false), seller.csrf()), 403, "FORBIDDEN");
            expectError(admin.send("POST", "/api/categories", Map.of("name", prefix + "csrf"), null), 403, "INVALID_CSRF");
            expectError(admin.get("/api/products?sort=category.name"), 400, "INVALID_SORT");
            expectError(admin.get("/api/products?page=2147483647"), 400, "INVALID_PAGE");
            body(admin.get("/api/products?size=101"), 400);
        }
    }

    @Test
    void productActivationAndCategoryDeactivationCannotBothSucceed() throws Exception {
        try (var first = login(UserRole.ADMIN); var second = login(UserRole.ADMIN);
                var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var firstToken = first.csrf();
            var secondToken = second.csrf();
            long category = createCategory(first, firstToken, "Concurrent");
            long product = createProduct(first, firstToken, "concurrent", "Example", category);
            String productStatus = "/api/products/" + product + "/status";
            body(first.send("PATCH", productStatus, Map.of("active", false), firstToken), 200);
            var start = new CyclicBarrier(2);
            var activate = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return first.send("PATCH", productStatus, Map.of("active", true), firstToken);
            });
            var deactivate = executor.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return second.send("PATCH", "/api/categories/" + category + "/status", Map.of("active", false), secondToken);
            });
            assertThat(List.of(activate.get(10, TimeUnit.SECONDS).statusCode(), deactivate.get(10, TimeUnit.SECONDS).statusCode()))
                    .containsExactlyInAnyOrder(200, 409);
            var state = body(first.get("/api/products/" + product), 200);
            assertThat(state.get("active").asBoolean()).isEqualTo(state.get("category").get("active").asBoolean());
        }
    }

    @Test
    void editWaitsForConcurrentStockWriterAndPreservesItsChange() throws Exception {
        try (var admin = login(UserRole.ADMIN); var executor = Executors.newVirtualThreadPerTaskExecutor();
                var stockWriter = dataSource.getConnection()) {
            var token = admin.csrf();
            long category = createCategory(admin, token, "Stock");
            long product = createProduct(admin, token, "stock", "Example", category);
            int blocker;
            try (var statement = stockWriter.createStatement(); var result = statement.executeQuery("select pg_backend_pid()")) {
                result.next();
                blocker = result.getInt(1);
            }
            stockWriter.setAutoCommit(false);
            try {
                try (var statement = stockWriter.prepareStatement("update products set stock_quantity = 7 where id = ?")) {
                    statement.setLong(1, product);
                    assertThat(statement.executeUpdate()).isEqualTo(1);
                }
                var editing = executor.submit(() -> admin.send("PUT", "/api/products/" + product,
                        Map.of("name", "Edited", "categoryId", category, "unitPrice", "9.00", "minimumStock", 1), token));
                boolean waiting = false;
                for (int attempt = 0; attempt < 40 && !editing.isDone(); attempt++) {
                    waiting = Boolean.TRUE.equals(jdbc.queryForObject("""
                            select exists (select 1 from pg_stat_activity where ? = any(pg_blocking_pids(pid)))
                            """, Boolean.class, blocker));
                    if (waiting) break;
                    Thread.sleep(50);
                }
                assertThat(waiting).isTrue();
                stockWriter.commit();
                var response = body(editing.get(10, TimeUnit.SECONDS), 200);
                assertThat(response.get("stockQuantity").asInt()).isEqualTo(7);
                assertThat(body(admin.get("/api/products/" + product), 200).get("name").asString()).isEqualTo("Edited");
            } finally {
                stockWriter.rollback();
            }
        }
    }

    @Test
    void rollsBackAndReturnsServiceUnavailableWhenTheRowRemainsLocked() throws Exception {
        try (var admin = login(UserRole.ADMIN); var stockWriter = dataSource.getConnection()) {
            var token = admin.csrf();
            long category = createCategory(admin, token, "Busy");
            long product = createProduct(admin, token, "busy", "Original", category);
            stockWriter.setAutoCommit(false);
            try (var lock = stockWriter.prepareStatement("select id from products where id = ? for update")) {
                lock.setLong(1, product);
                try (var locked = lock.executeQuery()) {
                    assertThat(locked.next()).isTrue();
                }
                expectError(admin.send("PUT", "/api/products/" + product,
                        Map.of("name", "Changed", "categoryId", category, "unitPrice", "9.00", "minimumStock", 1), token),
                        503, "RESOURCE_BUSY");
            } finally {
                stockWriter.rollback();
            }
            assertThat(body(admin.get("/api/products/" + product), 200).get("name").asString()).isEqualTo("Original");
        }
    }

    private ApiBrowser login(UserRole role) throws Exception {
        String name = prefix + UUID.randomUUID().toString();
        String password = "catalog-integration-fixture";
        users.save(new User(name, passwords.encode(password), role, Instant.now()));
        var browser = new ApiBrowser(port, json);
        body(browser.formLogin(name, password, browser.csrf()), 200);
        return browser;
    }

    private long createCategory(ApiBrowser admin, ApiBrowser.Csrf token, String name) throws Exception {
        return body(admin.send("POST", "/api/categories", Map.of("name", prefix + name), token), 201).get("id").asLong();
    }

    private long createProduct(ApiBrowser admin, ApiBrowser.Csrf token, String sku, String name, long categoryId) throws Exception {
        return body(admin.send("POST", "/api/products", Map.of("sku", prefix + sku, "name", name,
                "categoryId", categoryId, "unitPrice", "2.50", "minimumStock", 2), token), 201).get("id").asLong();
    }

    private JsonNode body(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        return json.readTree(response.body());
    }

    private void expectError(HttpResponse<String> response, int status, String code) {
        assertThat(body(response, status).get("code").asString()).isEqualTo(code);
    }
}
