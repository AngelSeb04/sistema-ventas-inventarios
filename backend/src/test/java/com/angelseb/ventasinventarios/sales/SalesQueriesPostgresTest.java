package com.angelseb.ventasinventarios.sales;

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

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "persistence.tests", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "app.bootstrap-admin.enabled=false")
class SalesQueriesPostgresTest {

    private static final String SALES = "/api/sales";
    private static final String DASHBOARD = "/api/dashboard";
    private static final String PASSWORD = "queries-integration-fixture";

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

    private final String prefix = "query-" + UUID.randomUUID().toString().substring(0, 8) + "-";

    @AfterEach
    void removeFixtures() {
        jdbc.update("delete from inventory_movements m using products p where p.id=m.product_id and starts_with(lower(p.sku), ?)", prefix);
        jdbc.update("delete from sale_items i using products p where p.id=i.product_id and starts_with(lower(p.sku), ?)", prefix);
        jdbc.update("delete from sales s using users u where u.id=s.user_id and starts_with(u.username, ?)", prefix);
        jdbc.update("delete from products where starts_with(lower(sku), ?)", prefix);
        jdbc.update("delete from categories where starts_with(lower(name), ?)", prefix);
        jdbc.update("delete from users where starts_with(username, ?)", prefix);
    }

    @Test
    void historyPaginatesAndFiltersByExactIdSellerAndInclusiveLimaDates() throws Exception {
        var product = product("history", "2.50", 1);
        User seller = user("seller", UserRole.VENDEDOR);
        try (var admin = login(user("admin", UserRole.ADMIN)); var selling = login(seller)) {
            var adminToken = admin.csrf();
            var sellerToken = selling.csrf();
            seed(admin, adminToken, product, 20);
            Instant limaMidnight = Instant.parse("2026-01-05T05:00:00Z");
            long before = sale(selling, sellerToken, limaMidnight.minusSeconds(1), item(product, 1));
            long first = sale(selling, sellerToken, limaMidnight, item(product, 2));
            long later = sale(selling, sellerToken, limaMidnight.plusSeconds(86399), item(product, 3));
            long end = sale(selling, sellerToken, limaMidnight.plusSeconds(86400), item(product, 4));
            long other = sale(admin, adminToken, limaMidnight.plusSeconds(60), item(product, 1));

            String filter = SALES + "?sellerId=" + seller.getId() + "&from=2026-01-05&to=2026-01-05&size=1&sort=soldAt,desc";
            var page = body(admin.get(filter), 200);
            assertThat(page.get("totalElements").asLong()).isEqualTo(2);
            assertThat(page.get("size").asInt()).isEqualTo(1);
            var row = page.get("items").get(0);
            assertThat(row.get("id").asLong()).isEqualTo(later);
            assertThat(row.get("totalUnits").asLong()).isEqualTo(3);
            assertThat(row.get("totalAmount").asString()).isEqualTo("7.50");
            assertThat(row.get("seller").get("id").asLong()).isEqualTo(seller.getId());
            assertThat(body(admin.get(filter + "&page=1"), 200).get("items").get(0).get("id").asLong()).isEqualTo(first);
            assertThat(body(admin.get(SALES + "?id=" + other), 200).get("totalElements").asLong()).isEqualTo(1);
            assertThat(body(admin.get(SALES + "?to=2026-01-05"), 200).get("totalElements").asLong()).isEqualTo(4);
            assertThat(body(admin.get(SALES + "?from=2026-01-06"), 200).get("items").get(0).get("id").asLong()).isEqualTo(end);
            assertThat(body(admin.get(SALES + "?sort=totalAmount,asc"), 200).get("items").get(0).get("id").asLong()).isEqualTo(before);
            expect(admin.get(SALES + "?from=2026-01-06&to=2026-01-05"), 400, "INVALID_DATE_RANGE");
            expect(admin.get(SALES + "?sort=seller.passwordHash"), 400, "INVALID_SORT");
            body(admin.get(SALES + "?id=-1"), 400);
            body(admin.get(SALES + "?size=101"), 400);
        }
    }

    @Test
    void historyAndDetailEnforceOwnershipAndKeepTheHistoricalPrice() throws Exception {
        var first = product("detail-a", "3.20", 1);
        var second = product("detail-b", "4.15", 1);
        User seller = user("seller", UserRole.VENDEDOR);
        User adminUser = user("admin", UserRole.ADMIN);
        try (var admin = login(adminUser); var selling = login(seller); var guest = new ApiBrowser(port, json)) {
            var token = admin.csrf();
            seed(admin, token, first, 10);
            seed(admin, token, second, 5);
            Instant at = Instant.parse("2026-01-05T16:00:00Z");
            long own = sale(selling, selling.csrf(), at, item(second, 1), item(first, 2));
            long foreign = sale(admin, token, at, item(first, 1));
            body(admin.send("PUT", "/api/products/" + first.getId(), Map.of("name", "Nuevo nombre",
                    "unitPrice", "9.00", "minimumStock", 0, "categoryId", first.getCategory().getId()), token), 200);

            assertThat(body(admin.get(SALES), 200).get("totalElements").asLong()).isEqualTo(2);
            var onlyOwn = body(selling.get(SALES), 200);
            assertThat(onlyOwn.get("totalElements").asLong()).isEqualTo(1);
            assertThat(onlyOwn.get("items").get(0).get("totalUnits").asLong()).isEqualTo(3);
            assertThat(body(selling.get(SALES + "?id=" + foreign), 200).get("totalElements").asLong()).isZero();
            expect(selling.get(SALES + "?sellerId=" + adminUser.getId()), 403, "FORBIDDEN");
            expect(selling.get(SALES + "/" + foreign), 404, "SALE_NOT_FOUND");
            expect(guest.get(SALES), 401, "AUTHENTICATION_REQUIRED");
            expect(guest.get(DASHBOARD + "/summary"), 401, "AUTHENTICATION_REQUIRED");
            body(admin.get(SALES + "/" + foreign), 200);
            var detail = body(selling.get(SALES + "/" + own), 200);
            assertThat(detail.get("soldAt").asString()).isEqualTo(at.toString());
            assertThat(detail.get("seller").get("id").asLong()).isEqualTo(seller.getId());
            assertThat(detail.get("seller").size()).isEqualTo(2);
            assertThat(detail.get("totalAmount").asString()).isEqualTo("10.55");
            assertThat(detail.get("items").size()).isEqualTo(2);
            var firstLine = detail.get("items").get(0);
            assertThat(firstLine.get("productId").asLong()).isEqualTo(first.getId());
            assertThat(firstLine.get("quantity").asInt()).isEqualTo(2);
            assertThat(firstLine.get("unitPrice").asString()).isEqualTo("3.20");
            assertThat(firstLine.get("subtotal").asString()).isEqualTo("6.40");
            assertThat(firstLine.get("productName").asString()).isEqualTo("Nuevo nombre");
        }
    }

    @Test
    void dashboardSeparatesSalesScopesAndUsesLimaDaysWithoutDuplicatingAmounts() throws Exception {
        var first = product("kpi-a", "2.00", 2);
        var second = product("kpi-b", "3.50", 9);
        product("kpi-empty", "1.00", 0);
        var inactive = product("kpi-inactive", "1.00", 0);
        LocalDate today = LocalDate.now(ZoneId.of("America/Lima"));
        Instant midnight = today.atTime(5, 0).toInstant(ZoneOffset.UTC);
        try (var admin = login(user("admin", UserRole.ADMIN)); var seller = login(user("seller", UserRole.VENDEDOR))) {
            var adminToken = admin.csrf();
            var sellerToken = seller.csrf();
            seed(admin, adminToken, first, 20);
            seed(admin, adminToken, second, 10);
            body(admin.send("PATCH", "/api/products/" + inactive.getId() + "/status", Map.of("active", false), adminToken), 200);
            body(admin.send("PATCH", "/api/categories/" + inactive.getCategory().getId() + "/status", Map.of("active", false), adminToken), 200);
            sale(admin, adminToken, midnight, item(first, 2), item(second, 2));
            sale(seller, sellerToken, midnight.plusSeconds(1), item(first, 1));
            sale(seller, sellerToken, midnight.minusSeconds(1), item(first, 3));
            sale(seller, sellerToken, midnight.minus(6, ChronoUnit.DAYS), item(first, 1));
            sale(seller, sellerToken, midnight.minus(6, ChronoUnit.DAYS).minusSeconds(1), item(first, 1));

            var global = body(admin.get(DASHBOARD + "/summary"), 200);
            var personal = body(seller.get(DASHBOARD + "/summary?sellerId=999999"), 200);
            assertThat(global.get("date").asString()).isEqualTo(today.toString());
            assertThat(global.get("totalAmount").asString()).isEqualTo("13.00");
            assertThat(global.get("saleCount").asLong()).isEqualTo(2);
            assertThat(personal.get("totalAmount").asString()).isEqualTo("2.00");
            assertThat(personal.get("saleCount").asLong()).isEqualTo(1);
            for (var summary : List.of(global, personal)) {
                assertThat(summary.get("activeProducts").asLong()).isEqualTo(3);
                assertThat(summary.get("lowStockProducts").asLong()).isEqualTo(2);
            }

            var trend = body(admin.get(DASHBOARD + "/sales-trend"), 200);
            var sellerTrend = body(seller.get(DASHBOARD + "/sales-trend"), 200);
            checkTrend(trend, today, List.of("2.00", "0.00", "0.00", "0.00", "0.00", "6.00", "13.00"));
            checkTrend(sellerTrend, today, List.of("2.00", "0.00", "0.00", "0.00", "0.00", "6.00", "2.00"));
        }
    }

    @Test
    void recentSalesLimitsResultsAndResolvesTimestampTiesById() throws Exception {
        var product = product("recent", "1.00", 1);
        Instant at = Instant.parse("2026-01-05T16:00:00Z");
        try (var admin = login(user("admin", UserRole.ADMIN)); var seller = login(user("seller", UserRole.VENDEDOR))) {
            var token = admin.csrf();
            seed(admin, token, product, 10);
            long own = sale(seller, seller.csrf(), at.minusSeconds(5), item(product, 1));
            var ids = new ArrayList<Long>();
            for (int index = 0; index < 6; index++) {
                ids.add(sale(admin, token, at, item(product, 1)));
            }
            var global = body(admin.get(DASHBOARD + "/recent-sales"), 200);
            var personal = body(seller.get(DASHBOARD + "/recent-sales"), 200);
            assertThat(global.size()).isEqualTo(5);
            for (int index = 0; index < 5; index++) {
                assertThat(global.get(index).get("id").asLong()).isEqualTo(ids.get(5 - index));
                assertThat(global.get(index).get("totalUnits").asLong()).isEqualTo(1);
            }
            assertThat(personal.size()).isEqualTo(1);
            assertThat(personal.get(0).get("id").asLong()).isEqualTo(own);
        }
    }

    @Test
    void emptyDashboardReturnsCountersAndSevenZeroAmounts() throws Exception {
        LocalDate today = LocalDate.now(ZoneId.of("America/Lima"));
        try (var seller = login(user("seller", UserRole.VENDEDOR))) {
            var summary = body(seller.get(DASHBOARD + "/summary"), 200);
            assertThat(summary.get("saleCount").asLong()).isZero();
            assertThat(summary.get("totalAmount").asString()).isEqualTo("0.00");
            assertThat(summary.get("activeProducts").asLong()).isZero();
            assertThat(summary.get("lowStockProducts").asLong()).isZero();
            assertThat(body(seller.get(DASHBOARD + "/recent-sales"), 200).size()).isZero();
            checkTrend(body(seller.get(DASHBOARD + "/sales-trend"), 200), today, java.util.Collections.nCopies(7, "0.00"));
        }
    }

    private static void checkTrend(JsonNode trend, LocalDate today, List<String> totals) {
        assertThat(trend.size()).isEqualTo(7);
        for (int index = 0; index < 7; index++) {
            assertThat(trend.get(index).get("date").asString()).isEqualTo(today.minusDays(6 - index).toString());
            assertThat(trend.get(index).get("totalAmount").asString()).isEqualTo(totals.get(index));
        }
    }

    private Product product(String suffix, String price, int minimumStock) {
        return products.save(new Product(categories.save(new Category(prefix + suffix)), prefix + suffix,
                "Producto " + suffix, new BigDecimal(price), minimumStock));
    }

    private User user(String suffix, UserRole role) {
        return users.save(new User(prefix + suffix, passwords.encode(PASSWORD), role, Instant.now()));
    }

    private ApiBrowser login(User user) throws Exception {
        var browser = new ApiBrowser(port, json);
        body(browser.formLogin(user.getUsername(), PASSWORD, browser.csrf()), 200);
        return browser;
    }

    private void seed(ApiBrowser admin, ApiBrowser.Csrf token, Product product, int quantity) throws Exception {
        body(admin.send("POST", "/api/inventory/entries", Map.of("productId", product.getId(), "quantity", quantity,
                "reason", "Stock de prueba"), token), 201);
    }

    private static Map<String, Number> item(Product product, int quantity) {
        return Map.of("productId", product.getId(), "quantity", quantity);
    }

    @SafeVarargs
    private final long sale(ApiBrowser browser, ApiBrowser.Csrf token, Instant at, Map<String, Number>... items) throws Exception {
        long id = body(browser.send("POST", SALES, Map.of("items", List.of(items)), token), 201).get("id").asLong();
        jdbc.update("update sales set sold_at=cast(? as timestamptz) where id=?", at.toString(), id);
        jdbc.update("""
                update inventory_movements set occurred_at=cast(? as timestamptz)
                where sale_item_id in (select id from sale_items where sale_id=?)
                """, at.toString(), id);
        return id;
    }

    private JsonNode body(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        return json.readTree(response.body());
    }

    private void expect(HttpResponse<String> response, int status, String code) {
        assertThat(body(response, status).get("code").asString()).isEqualTo(code);
    }
}
