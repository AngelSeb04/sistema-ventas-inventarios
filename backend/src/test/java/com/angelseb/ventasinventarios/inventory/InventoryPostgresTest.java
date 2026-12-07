package com.angelseb.ventasinventarios.inventory;

import com.angelseb.ventasinventarios.catalog.entity.Category;
import com.angelseb.ventasinventarios.catalog.entity.Product;
import com.angelseb.ventasinventarios.catalog.repository.CategoryRepository;
import com.angelseb.ventasinventarios.catalog.repository.ProductRepository;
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
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "persistence.tests", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "app.bootstrap-admin.enabled=false")
class InventoryPostgresTest {

    private static final String API = "/api/inventory";
    private static final String MOVEMENTS = API + "/movements";
    private static final String PASSWORD = "inventory-integration-fixture";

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
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private PasswordEncoder passwords;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;

    private final String prefix = "inv-" + UUID.randomUUID().toString().substring(0, 8) + "-";

    @AfterEach
    void removeFixtures() {
        jdbc.update("delete from inventory_movements m using products p where p.id = m.product_id and starts_with(lower(p.sku), ?)", prefix);
        jdbc.update("delete from products where starts_with(lower(sku), ?)", prefix);
        jdbc.update("delete from categories where starts_with(lower(name), ?)", prefix);
        jdbc.update("delete from users where starts_with(username, ?)", prefix);
    }

    @Test
    void entriesAndBothAdjustmentsMaintainStockAndTraceability() throws Exception {
        User actor = user("admin", UserRole.ADMIN);
        Product product = product("main");
        try (var admin = login(actor)) {
            var token = admin.csrf();
            var response = entry(admin, token, product, 5, "  Recepción  ");
            var created = body(response, 201);
            long id = created.get("id").asLong();
            assertThat(response.headers().firstValue("Location")).contains(MOVEMENTS + "/" + id);
            assertThat(created.get("userId").asLong()).isEqualTo(actor.getId());
            assertThat(created.get("username").asString()).isEqualTo(actor.getUsername());
            assertThat(created.get("reason").asString()).isEqualTo("Recepción");
            assertThat(created.get("type").asString()).isEqualTo("ENTRY");
            assertThat(created.get("quantityDelta").asInt()).isEqualTo(5);
            assertThat(Instant.parse(created.get("occurredAt").asString())).isBeforeOrEqualTo(Instant.now());
            assertThat(body(adjust(admin, token, product, 3, "INCREASE"), 201).get("quantityDelta").asInt()).isEqualTo(3);
            assertThat(body(adjust(admin, token, product, 6, "DECREASE"), 201).get("quantityDelta").asInt()).isEqualTo(-6);
            assertThat(body(admin.get(MOVEMENTS + "/" + id), 200).get("productId").asLong()).isEqualTo(product.getId());
            assertThat(body(admin.get(API + "/stock?search=" + prefix + "&lowStock=true"), 200)
                    .get("items").get(0).get("stockQuantity").asInt()).isEqualTo(2);
            assertBalance(product, 2, 3);
        }
    }

    @Test
    void validatesQuantityReasonBoundsAndServerOwnedFields() throws Exception {
        Product product = product("bounds");
        User actor = user("admin", UserRole.ADMIN);
        try (var admin = login(actor)) {
            var token = admin.csrf();
            for (Object value : List.of(0, -1, new BigDecimal("1.5"), 2147483648L)) {
                body(entry(admin, token, product, value, "Prueba"), 400);
            }
            for (String reason : List.of("  ", "x".repeat(251))) {
                body(admin.send("POST", API + "/adjustments", Map.of("productId", product.getId(), "quantity", 1,
                        "direction", "DECREASE", "reason", reason), token), 400);
            }
            body(admin.send("POST", API + "/entries", Map.of("productId", product.getId(), "quantity", 1,
                    "reason", "Prueba", "userId", actor.getId()), token), 400);
            body(admin.send("POST", API + "/entries", Map.of("productId", product.getId(), "quantity", 1,
                    "reason", "Prueba", "type", "SALE"), token), 400);
            expect(adjust(admin, token, product, 1, "DECREASE"), 409, "INSUFFICIENT_STOCK");
            body(entry(admin, token, product, Integer.MAX_VALUE, "Capacidad máxima"), 201);
            expect(entry(admin, token, product, 1, "Desborde"), 409, "STOCK_OVERFLOW");
            expect(adjust(admin, token, product, 1, "INCREASE"), 409, "STOCK_OVERFLOW");
            assertBalance(product, Integer.MAX_VALUE, 1);
        }
    }

    @Test
    void inactivatedProductsAllowCorrectionsWithoutBecomingCommerciallyActive() throws Exception {
        Product product = product("inactive");
        try (var admin = login(user("admin", UserRole.ADMIN))) {
            var token = admin.csrf();
            body(entry(admin, token, product, 3, "Inicial"), 201);
            body(admin.send("PATCH", "/api/products/" + product.getId() + "/status", Map.of("active", false), token), 200);
            body(admin.send("PATCH", "/api/categories/" + product.getCategory().getId() + "/status", Map.of("active", false), token), 200);
            expect(entry(admin, token, product, 1, "Entrada"), 409, "INACTIVE_PRODUCT");
            body(adjust(admin, token, product, 2, "INCREASE"), 201);
            body(adjust(admin, token, product, 3, "DECREASE"), 201);
            var stock = body(admin.get(API + "/stock?search=" + prefix), 200).get("items").get(0);
            assertThat(stock.get("active").asBoolean()).isFalse();
            assertThat(stock.get("category").get("active").asBoolean()).isFalse();
            assertThat(stock.get("lowStock").asBoolean()).isFalse();
            assertBalance(product, 2, 3);
        }
    }

    @Test
    void historyFiltersByActorProductTypeAndInclusiveLimaDates() throws Exception {
        Product product = product("history");
        User first = user("first", UserRole.ADMIN);
        try (var admin = login(first); var other = login(user("other", UserRole.ADMIN))) {
            var token = admin.csrf();
            long before = body(entry(admin, token, product, 1, "Antes"), 201).get("id").asLong();
            long start = body(entry(admin, token, product, 1, "Inicio"), 201).get("id").asLong();
            long later = body(entry(admin, token, product, 1, "Dentro"), 201).get("id").asLong();
            long end = body(entry(admin, token, product, 1, "Fin excluido"), 201).get("id").asLong();
            long otherUser = body(entry(other, other.csrf(), product, 1, "Otro"), 201).get("id").asLong();
            long adjustment = body(adjust(admin, token, product, 1, "INCREASE"), 201).get("id").asLong();
            moveDate(before, "2026-01-04T04:59:59Z");
            moveDate(start, "2026-01-04T05:00:00Z");
            moveDate(later, "2026-01-05T04:59:59Z");
            moveDate(end, "2026-01-05T05:00:00Z");
            moveDate(otherUser, "2026-01-04T06:00:00Z");
            moveDate(adjustment, "2026-01-04T06:00:00Z");
            String query = MOVEMENTS + "?productId=" + product.getId() + "&type=ENTRY&userId=" + first.getId()
                    + "&from=2026-01-04&to=2026-01-04&size=1&sort=occurredAt,desc";
            var page = body(admin.get(query), 200);
            assertThat(page.get("totalElements").asInt()).isEqualTo(2);
            assertThat(page.get("items").get(0).get("id").asLong()).isEqualTo(later);
            assertThat(body(admin.get(query + "&page=1"), 200).get("items").get(0).get("id").asLong()).isEqualTo(start);
            assertThat(body(admin.get(MOVEMENTS), 200).get("items").get(0).get("id").asLong()).isEqualTo(end);
            assertThat(body(admin.get(MOVEMENTS + "?productId=" + product.getId() + "&to=2026-01-04"), 200)
                    .get("totalElements").asInt()).isEqualTo(5);
            expect(admin.get(MOVEMENTS + "?from=2026-01-05&to=2026-01-04"), 400, "INVALID_DATE_RANGE");
            body(admin.get(MOVEMENTS + "?size=101"), 400);
            expect(admin.get(MOVEMENTS + "/999999999"), 404, "MOVEMENT_NOT_FOUND");
        }
    }

    @Test
    void protectsInventoryAndKeepsTheHistoryReadOnlyOverHttp() throws Exception {
        Product product = product("permissions");
        try (var admin = login(user("admin", UserRole.ADMIN)); var seller = login(user("seller", UserRole.VENDEDOR));
                var guest = new ApiBrowser(port, json)) {
            expect(guest.get(MOVEMENTS), 401, "AUTHENTICATION_REQUIRED");
            expect(seller.get(API + "/stock"), 403, "FORBIDDEN");
            expect(seller.get(MOVEMENTS), 403, "FORBIDDEN");
            expect(adjust(seller, seller.csrf(), product, 1, "INCREASE"), 403, "FORBIDDEN");
            assertThat(body(seller.get("/api/products?lowStock=true&search=" + prefix), 200).get("totalElements").asInt()).isEqualTo(1);
            expect(entry(admin, null, product, 1, "Prueba"), 403, "INVALID_CSRF");
            var token = admin.csrf();
            long id = body(entry(admin, token, product, 1, "Guardado"), 201).get("id").asLong();
            body(admin.send("PATCH", MOVEMENTS + "/" + id, Map.of("reason", "Cambio"), token), 405);
            body(admin.send("POST", MOVEMENTS, Map.of("type", "SALE"), token), 405);
            assertBalance(product, 1, 1);
        }
    }

    @Test
    void rollbackAfterTheStockUpdateAlsoDiscardsTheMovement() throws Exception {
        Product product = product("rollback");
        try (var admin = login(user("admin", UserRole.ADMIN))) {
            var token = admin.csrf();
            jdbc.execute("""
                    create function inventory_fixture_reject_after_stock() returns trigger language plpgsql as $$
                    begin
                        if new.reason = 'Fallo al confirmar' and (select stock_quantity from products where id = new.product_id) = 11 then
                            raise exception 'Simulated commit failure after stock update';
                        end if;
                        return new;
                    end;
                    $$
                    """);
            try {
                jdbc.execute("""
                        create constraint trigger inventory_fixture_fail_on_commit after insert on inventory_movements
                        deferrable initially deferred for each row execute function inventory_fixture_reject_after_stock()
                        """);
                body(entry(admin, token, product, 11, "Fallo al confirmar"), 500);
                assertBalance(product, 0, 0);
                body(entry(admin, token, product, 2, "Reintento válido"), 201);
                assertBalance(product, 2, 1);
            } finally {
                jdbc.execute("drop trigger if exists inventory_fixture_fail_on_commit on inventory_movements");
                jdbc.execute("drop function inventory_fixture_reject_after_stock()");
            }
        }
    }

    @Test
    void concurrentEntriesAndReductionsNeverLoseUpdatesOrMakeStockNegative() throws Exception {
        Product product = product("parallel");
        try (var first = login(user("first", UserRole.ADMIN)); var second = login(user("second", UserRole.ADMIN))) {
            var firstToken = first.csrf();
            var secondToken = second.csrf();
            var entries = concurrently(product, () -> entry(first, firstToken, product, 4, "Recepción A"),
                    () -> entry(second, secondToken, product, 5, "Recepción B"));
            assertThat(entries).extracting(HttpResponse::statusCode).containsExactly(201, 201);
            assertBalance(product, 9, 2);
            var adjustments = concurrently(product, () -> adjust(first, firstToken, product, 6, "DECREASE"),
                    () -> adjust(second, secondToken, product, 6, "DECREASE"));
            assertThat(adjustments).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
            expect(adjustments.stream().filter(response -> response.statusCode() == 409).findFirst().orElseThrow(),
                    409, "INSUFFICIENT_STOCK");
            assertBalance(product, 3, 3);
        }
    }

    @Test
    void concurrentCatalogEditAndInventoryEntryBothPersist() throws Exception {
        Product product = product("edit");
        try (var admin = login(user("admin", UserRole.ADMIN)); var stock = login(user("stock", UserRole.ADMIN))) {
            var token = admin.csrf();
            var stockToken = stock.csrf();
            String path = "/api/products/" + product.getId();
            var results = concurrently(product, () -> admin.send("PUT", path, Map.of("name", "Nuevo nombre", "unitPrice", "10.00",
                    "minimumStock", 2, "categoryId", product.getCategory().getId()), token),
                    () -> entry(stock, stockToken, product, 7, "Recepción"));
            assertThat(results).extracting(HttpResponse::statusCode).containsExactly(200, 201);
            assertThat(body(admin.get(path), 200).get("name").asString()).isEqualTo("Nuevo nombre");
            assertBalance(product, 7, 1);
        }
    }

    @Test
    void lockTimeoutReturns503WithoutChangingTheBalanceOrHistory() throws Exception {
        Product product = product("locked");
        try (var admin = login(user("admin", UserRole.ADMIN)); Connection blocker = dataSource.getConnection()) {
            var token = admin.csrf();
            blocker.setAutoCommit(false);
            try (var statement = blocker.prepareStatement("select id from products where id = ? for update")) {
                statement.setLong(1, product.getId());
                try (var row = statement.executeQuery()) {
                    assertThat(row.next()).isTrue();
                }
                expect(entry(admin, token, product, 1, "Espera"), 503, "RESOURCE_BUSY");
            } finally {
                blocker.rollback();
            }
            assertBalance(product, 0, 0);
        }
    }

    private void moveDate(long movementId, String timestamp) {
        jdbc.update("update inventory_movements set occurred_at = cast(? as timestamptz) where id = ?", timestamp, movementId);
    }

    private void assertBalance(Product product, int expected, int expectedMovements) {
        assertThat(jdbc.queryForObject("select stock_quantity from products where id = ?", Integer.class, product.getId()))
                .isEqualTo(expected);
        assertThat(jdbc.queryForObject("select coalesce(sum(quantity_delta),0) from inventory_movements where product_id = ?",
                Long.class, product.getId())).isEqualTo((long) expected);
        assertThat(jdbc.queryForObject("select count(*) from inventory_movements where product_id = ?", Integer.class, product.getId()))
                .isEqualTo(expectedMovements);
    }

    private List<HttpResponse<String>> concurrently(Product product, Callable<HttpResponse<String>> first,
            Callable<HttpResponse<String>> second) throws Exception {
        var barrier = new CyclicBarrier(2);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor(); var blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (var lock = blocker.prepareStatement("select id from products where id = ? for update")) {
                lock.setLong(1, product.getId());
                try (var row = lock.executeQuery()) {
                    assertThat(row.next()).isTrue();
                }
            }
            var one = executor.submit(() -> { barrier.await(5, TimeUnit.SECONDS); return first.call(); });
            var two = executor.submit(() -> { barrier.await(5, TimeUnit.SECONDS); return second.call(); });
            try {
                int waiting = 0;
                for (int attempt = 0; attempt < 45 && !one.isDone() && !two.isDone(); attempt++) {
                    waiting = jdbc.queryForObject("""
                            select count(*) from pg_stat_activity where datname = current_database()
                                and wait_event_type = 'Lock' and query like '%products%'
                            """, Integer.class);
                    if (waiting >= 2) break;
                    Thread.sleep(50);
                }
                assertThat(waiting).isGreaterThanOrEqualTo(2);
            } finally {
                blocker.rollback();
            }
            return List.of(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
        }
    }

    private Product product(String suffix) {
        var category = categories.save(new Category(prefix + suffix));
        return products.save(new Product(category, prefix + suffix, "Producto " + suffix, new BigDecimal("1.50"), 2));
    }

    private User user(String suffix, UserRole role) {
        return users.save(new User(prefix + suffix, passwords.encode(PASSWORD), role, Instant.now()));
    }

    private ApiBrowser login(User user) throws Exception {
        var browser = new ApiBrowser(port, json);
        body(browser.formLogin(user.getUsername(), PASSWORD, browser.csrf()), 200);
        return browser;
    }

    private HttpResponse<String> entry(ApiBrowser admin, ApiBrowser.Csrf token, Product product, Object quantity, String reason) throws Exception {
        return admin.send("POST", API + "/entries", Map.of("productId", product.getId(), "quantity", quantity, "reason", reason), token);
    }

    private HttpResponse<String> adjust(ApiBrowser admin, ApiBrowser.Csrf token, Product product, int quantity, String direction) throws Exception {
        return admin.send("POST", API + "/adjustments", Map.of("productId", product.getId(), "quantity", quantity,
                "direction", direction, "reason", "Corrección de inventario"), token);
    }

    private JsonNode body(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        return json.readTree(response.body());
    }

    private void expect(HttpResponse<String> response, int status, String code) {
        assertThat(body(response, status).get("code").asString()).isEqualTo(code);
    }
}
