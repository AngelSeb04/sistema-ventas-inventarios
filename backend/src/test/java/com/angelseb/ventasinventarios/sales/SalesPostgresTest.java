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

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(named = "persistence.tests", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "app.bootstrap-admin.enabled=false")
class SalesPostgresTest {

    private static final String API = "/api/sales";
    private static final String FIXTURE_PASSWORD = "sales-integration-fixture";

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

    private final String prefix = "sale-" + UUID.randomUUID().toString().substring(0, 8) + "-";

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
    void sellerConfirmsSingleItemAtCurrentPriceAndPreservesItsHistory() throws Exception {
        Product product = product("single", "2.50");
        User seller = user("seller", UserRole.VENDEDOR);
        try (var admin = login(user("admin", UserRole.ADMIN)); var selling = login(seller)) {
            var token = admin.csrf();
            seed(admin, token, product, 5);
            body(edit(admin, token, product, "3.10"), 200);
            var result = body(sale(selling, selling.csrf(), List.of(item(product, 2))), 201);
            assertThat(result.get("seller").get("id").asLong()).isEqualTo(seller.getId());
            assertThat(result.get("seller").get("username").asString()).isEqualTo(seller.getUsername());
            assertThat(Instant.parse(result.get("soldAt").asString())).isBeforeOrEqualTo(Instant.now());
            assertThat(result.get("totalAmount").asString()).isEqualTo("6.20");
            var row = result.get("items").get(0);
            assertThat(row.get("unitPrice").asString()).isEqualTo("3.10");
            assertThat(row.get("subtotal").asString()).isEqualTo("6.20");
            assertThat(row.get("sku").asString()).isEqualTo(product.getSku());
            assertThat(row.get("quantity").asInt()).isEqualTo(2);
            body(edit(admin, token, product, "4.70"), 200);
            assertThat(jdbc.queryForObject("select unit_price from sale_items where id = ?", BigDecimal.class, row.get("id").asLong()))
                    .isEqualByComparingTo("3.10");
            assertSalesState(1, new State(product, 3, 1));
        }
    }

    @Test
    void adminConfirmsMultipleProductsWithExactSubtotals() throws Exception {
        Product first = product("first", "0.10");
        Product second = product("second", "1.15");
        User adminUser = user("admin", UserRole.ADMIN);
        try (var admin = login(adminUser)) {
            var token = admin.csrf();
            seed(admin, token, first, 3);
            seed(admin, token, second, 3);
            var response = body(sale(admin, token, List.of(item(second, 2), item(first, 3))), 201);
            assertThat(response.get("seller").get("id").asLong()).isEqualTo(adminUser.getId());
            var items = response.get("items");
            assertThat(items.get(0).get("productId").asLong()).isEqualTo(first.getId());
            assertThat(items.get(0).get("subtotal").asString()).isEqualTo("0.30");
            assertThat(items.get(1).get("subtotal").asString()).isEqualTo("2.30");
            assertThat(response.get("totalAmount").asString()).isEqualTo("2.60");
            assertSalesState(1, new State(first, 0, 1), new State(second, 1, 1));
        }
    }

    @Test
    void rejectsInvalidItemsDuplicatesAndClientOwnedFields() throws Exception {
        Product product = product("invalid", "2.00");
        try (var admin = login(user("admin", UserRole.ADMIN))) {
            var token = admin.csrf();
            body(sale(admin, token, List.of()), 400);
            body(sale(admin, token, java.util.Collections.singletonList(null)), 400);
            for (var invalid : List.of(0, -1, new BigDecimal("1.5"), 2147483648L)) {
                body(sale(admin, token, List.of(Map.of("productId", product.getId(), "quantity", invalid))), 400);
            }
            body(sale(admin, token, List.of(Map.of("productId", 1.5, "quantity", 1))), 400);
            expect(sale(admin, token, List.of(item(product, 1), item(product, 1))), 400, "DUPLICATE_PRODUCT");
            for (String field : List.of("unitPrice", "subtotal")) {
                body(sale(admin, token, List.of(Map.of("productId", product.getId(), "quantity", 1, field, 1))), 400);
            }
            for (String field : List.of("sellerId", "soldAt", "totalAmount")) {
                body(admin.send("POST", API, Map.of("items", List.of(item(product, 1)), field, 1), token), 400);
            }
            assertSalesState(0, new State(product, 0, 0));
        }
    }

    @Test
    void rejectsMissingInactiveAndInsufficientProductsWithoutPartialWrites() throws Exception {
        Product first = product("available", "3.10");
        Product second = product("unavailable", "2.25");
        try (var admin = login(user("admin", UserRole.ADMIN))) {
            var token = admin.csrf();
            seed(admin, token, first, 4);
            seed(admin, token, second, 1);
            expect(sale(admin, token, List.of(Map.of("productId", Long.MAX_VALUE, "quantity", 1))), 404, "PRODUCT_NOT_FOUND");
            expect(sale(admin, token, List.of(item(first, 2), item(second, 2))), 409, "INSUFFICIENT_STOCK");
            assertSalesState(0, new State(first, 4, 0), new State(second, 1, 0));
            body(admin.send("PATCH", "/api/products/" + second.getId() + "/status", Map.of("active", false), token), 200);
            expect(sale(admin, token, List.of(item(second, 1))), 409, "INACTIVE_PRODUCT");
            jdbc.update("update products set active=true where id=?", second.getId());
            jdbc.update("update categories set active=false where id=?", second.getCategory().getId());
            expect(sale(admin, token, List.of(item(second, 1))), 409, "INACTIVE_PRODUCT");
            assertSalesState(0, new State(first, 4, 0), new State(second, 1, 0));
        }
    }

    @Test
    void rejectsMonetaryOverflowInASubtotalOrOnlyInTheTotal() throws Exception {
        Product first = product("large-a", "60000000000000000.00");
        Product second = product("large-b", "50000000000000000.00");
        try (var admin = login(user("admin", UserRole.ADMIN))) {
            var token = admin.csrf();
            seed(admin, token, first, 2);
            seed(admin, token, second, 1);
            expect(sale(admin, token, List.of(item(first, 2))), 409, "SALE_AMOUNT_OVERFLOW");
            expect(sale(admin, token, List.of(item(first, 1), item(second, 1))), 409, "SALE_AMOUNT_OVERFLOW");
            assertSalesState(0, new State(first, 2, 0), new State(second, 1, 0));
        }
    }

    @Test
    void requiresAuthenticationAndCsrfAndDoesNotPermitSaleEdits() throws Exception {
        Product product = product("guard", "1.00");
        try (var admin = login(user("admin", UserRole.ADMIN)); var guest = new ApiBrowser(port, json)) {
            var token = admin.csrf();
            seed(admin, token, product, 1);
            expect(sale(guest, guest.csrf(), List.of(item(product, 1))), 401, "AUTHENTICATION_REQUIRED");
            expect(sale(admin, null, List.of(item(product, 1))), 403, "INVALID_CSRF");
            long id = body(sale(admin, token, List.of(item(product, 1))), 201).get("id").asLong();
            expect(admin.send("DELETE", API + "/" + id, null, token), 403, "FORBIDDEN");
            assertSalesState(1, new State(product, 0, 1));
        }
    }

    @Test
    void rollsBackAllFourTablesWhenCommitFailsAfterStockAndLedgerWrites() throws Exception {
        Product first = product("rollback-a", "2.00");
        Product second = product("rollback-b", "3.00");
        try (var admin = login(user("admin", UserRole.ADMIN))) {
            var token = admin.csrf();
            seed(admin, token, first, 5);
            seed(admin, token, second, 5);
            jdbc.execute("""
                    create function sale_fixture_reject_at_commit() returns trigger language plpgsql as $$
                    begin
                        if (select count(*) from sale_items i join products p on p.id=i.product_id
                                where i.sale_id=new.id and p.stock_quantity=3)=2
                            and (select count(*) from inventory_movements m join sale_items i on i.id=m.sale_item_id
                                where i.sale_id=new.id and m.type='SALE')=2 then
                            raise exception 'Simulated failure after confirming all sale writes';
                        end if;
                        return new;
                    end;
                    $$
                    """);
            try {
                jdbc.execute("""
                        create constraint trigger sale_fixture_fail_on_commit after insert on sales
                        deferrable initially deferred for each row execute function sale_fixture_reject_at_commit()
                        """);
                expect(sale(admin, token, List.of(item(first, 2), item(second, 2))), 500, "INTERNAL_ERROR");
                assertSalesState(0, new State(first, 5, 0), new State(second, 5, 0));
            } finally {
                jdbc.execute("drop trigger if exists sale_fixture_fail_on_commit on sales");
                jdbc.execute("drop function sale_fixture_reject_at_commit()");
            }
            body(sale(admin, token, List.of(item(first, 2), item(second, 2))), 201);
            assertSalesState(1, new State(first, 3, 1), new State(second, 3, 1));
        }
    }

    @Test
    void concurrentSalesWithInsufficientStockConfirmOnlyOne() throws Exception {
        Product product = product("contested", "5.00");
        try (var first = login(user("admin", UserRole.ADMIN)); var second = login(user("seller", UserRole.VENDEDOR))) {
            var firstToken = first.csrf();
            var secondToken = second.csrf();
            seed(first, firstToken, product, 5);
            var results = concurrent(product, List.of(() -> sale(first, firstToken, List.of(item(product, 4))),
                    () -> sale(second, secondToken, List.of(item(product, 4)))));
            assertThat(results).extracting(HttpResponse::statusCode).containsExactlyInAnyOrder(201, 409);
            expect(results.stream().filter(result -> result.statusCode() == 409).findFirst().orElseThrow(),
                    409, "INSUFFICIENT_STOCK");
            assertSalesState(1, new State(product, 1, 1));
        }
    }

    @Test
    void concurrentSalesWithSufficientStockBothConfirm() throws Exception {
        Product product = product("enough", "5.00");
        try (var first = login(user("admin", UserRole.ADMIN)); var second = login(user("seller", UserRole.VENDEDOR))) {
            var firstToken = first.csrf();
            var secondToken = second.csrf();
            seed(first, firstToken, product, 12);
            var results = concurrent(product, List.of(() -> sale(first, firstToken, List.of(item(product, 4))),
                    () -> sale(second, secondToken, List.of(item(product, 5)))));
            assertThat(results).extracting(HttpResponse::statusCode).containsExactly(201, 201);
            assertSalesState(2, new State(product, 3, 2));
        }
    }

    @Test
    void concurrentCartsInOppositeOrderUseTheSameLockOrder() throws Exception {
        Product lower = product("lower", "5.00");
        Product higher = product("higher", "2.00");
        try (var first = login(user("admin", UserRole.ADMIN)); var second = login(user("seller", UserRole.VENDEDOR))) {
            var firstToken = first.csrf();
            var secondToken = second.csrf();
            seed(first, firstToken, lower, 8);
            seed(first, firstToken, higher, 8);
            var results = concurrent(lower, List.of(() -> sale(first, firstToken, List.of(item(lower, 2), item(higher, 3))),
                    () -> sale(second, secondToken, List.of(item(higher, 2), item(lower, 1)))));
            assertThat(results).extracting(HttpResponse::statusCode).containsExactly(201, 201);
            assertSalesState(2, new State(lower, 5, 2), new State(higher, 3, 2));
        }
    }

    @Test
    void concurrentSaleInventoryAdjustmentAndCatalogEditPreserveAllWrites() throws Exception {
        Product product = product("mixed", "5.00");
        try (var admin = login(user("admin", UserRole.ADMIN)); var editor = login(user("editor", UserRole.ADMIN));
                var seller = login(user("seller", UserRole.VENDEDOR))) {
            var adminToken = admin.csrf();
            var editorToken = editor.csrf();
            var sellerToken = seller.csrf();
            seed(admin, adminToken, product, 10);
            var results = concurrent(product, List.of(() -> sale(seller, sellerToken, List.of(item(product, 3))),
                    () -> admin.send("POST", "/api/inventory/adjustments", Map.of("productId", product.getId(),
                            "quantity", 2, "direction", "DECREASE", "reason", "Corrección"), adminToken),
                    () -> edit(editor, editorToken, product, "7.00")));
            var sale = body(results.get(0), 201);
            body(results.get(1), 201);
            body(results.get(2), 200);
            var line = sale.get("items").get(0);
            assertThat(line.get("unitPrice").asString()).isIn("5.00", "7.00");
            assertThat(jdbc.queryForObject("select unit_price from sale_items where id=?", BigDecimal.class, line.get("id").asLong()))
                    .isEqualByComparingTo(line.get("unitPrice").asString());
            assertThat(jdbc.queryForObject("select unit_price from products where id=?", BigDecimal.class, product.getId()))
                    .isEqualByComparingTo("7.00");
            assertThat(jdbc.queryForObject("select count(*) from inventory_movements where product_id=? and type='ADJUSTMENT' and quantity_delta=-2",
                    Long.class, product.getId())).isEqualTo(1);
            assertSalesState(1, new State(product, 5, 1));
        }
    }

    @Test
    void timeoutOnTheSecondProductLeavesNoPartialSaleAndReleasesTheFirstLock() throws Exception {
        Product lower = product("free", "1.00");
        Product higher = product("locked", "1.00");
        try (var admin = login(user("admin", UserRole.ADMIN)); var blocker = dataSource.getConnection()) {
            var token = admin.csrf();
            seed(admin, token, lower, 3);
            seed(admin, token, higher, 3);
            lock(blocker, higher);
            try {
                expect(sale(admin, token, List.of(item(higher, 1), item(lower, 1))), 503, "RESOURCE_BUSY");
                assertSalesState(0, new State(lower, 3, 0), new State(higher, 3, 0));
                body(sale(admin, token, List.of(item(lower, 1))), 201);
                assertSalesState(1, new State(lower, 2, 1), new State(higher, 3, 0));
            } finally {
                blocker.rollback();
            }
        }
    }

    private void assertSalesState(int headers, State... products) {
        assertThat(jdbc.queryForObject("""
                select count(*) from sales s join users u on u.id=s.user_id where starts_with(u.username, ?)
                """, Long.class, prefix)).isEqualTo(headers);
        assertThat(jdbc.queryForObject("""
                select count(*) from sales s join users u on u.id=s.user_id where starts_with(u.username, ?)
                    and s.total_amount is distinct from (select sum(i.line_total) from sale_items i where i.sale_id=s.id)
                """, Long.class, prefix)).isZero();
        for (var expected : products) {
            long id = expected.product().getId();
            assertThat(jdbc.queryForObject("select stock_quantity from products where id=?", Integer.class, id)).isEqualTo(expected.stock());
            assertThat(jdbc.queryForObject("select coalesce(sum(quantity_delta),0) from inventory_movements where product_id=?",
                    Long.class, id)).isEqualTo(expected.stock());
            assertThat(jdbc.queryForObject("select count(*) from sale_items where product_id=?", Long.class, id)).isEqualTo(expected.lines());
            assertThat(jdbc.queryForObject("select count(*) from inventory_movements where product_id=? and type='SALE'",
                    Long.class, id)).isEqualTo(expected.lines());
            assertThat(jdbc.queryForObject("""
                    select count(*) from sale_items i join sales s on s.id=i.sale_id
                    left join inventory_movements m on m.sale_item_id=i.id and m.product_id=i.product_id and m.type='SALE'
                    where i.product_id=? and (m.id is null or m.user_id<>s.user_id
                        or m.occurred_at<>s.sold_at or m.quantity_delta<>-i.quantity)
                    """, Long.class, id)).isZero();
        }
    }

    private List<HttpResponse<String>> concurrent(Product blocked, List<Callable<HttpResponse<String>>> requests) throws Exception {
        var barrier = new CyclicBarrier(requests.size());
        try (var executor = Executors.newVirtualThreadPerTaskExecutor(); var blocker = dataSource.getConnection()) {
            lock(blocker, blocked);
            var cases = new ArrayList<Future<HttpResponse<String>>>();
            for (var action : requests) {
                cases.add(executor.submit(() -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    return action.call();
                }));
            }
            try {
                int waiting = 0;
                for (int attempt = 0; attempt < 50; attempt++) {
                    waiting = jdbc.queryForObject("""
                            select count(*) from pg_stat_activity where datname=current_database()
                                and wait_event_type='Lock' and query like '%products%'
                            """, Integer.class);
                    if (waiting >= requests.size()) break;
                    Thread.sleep(50);
                }
                assertThat(waiting).isGreaterThanOrEqualTo(requests.size());
            } finally {
                blocker.rollback();
            }
            var results = new ArrayList<HttpResponse<String>>();
            for (var request : cases) {
                results.add(request.get(12, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    private static void lock(Connection blocker, Product product) throws Exception {
        blocker.setAutoCommit(false);
        try (var statement = blocker.prepareStatement("select id from products where id=? for update")) {
            statement.setLong(1, product.getId());
            try (var row = statement.executeQuery()) {
                assertThat(row.next()).isTrue();
            }
        }
    }

    private Product product(String suffix, String unitPrice) {
        var category = categories.save(new Category(prefix + suffix));
        return products.save(new Product(category, prefix + suffix, "Producto " + suffix, new BigDecimal(unitPrice), 0));
    }

    private User user(String suffix, UserRole role) {
        return users.save(new User(prefix + suffix, passwords.encode(FIXTURE_PASSWORD), role, Instant.now()));
    }

    private ApiBrowser login(User user) throws Exception {
        var browser = new ApiBrowser(port, json);
        body(browser.formLogin(user.getUsername(), FIXTURE_PASSWORD, browser.csrf()), 200);
        return browser;
    }

    private void seed(ApiBrowser admin, ApiBrowser.Csrf token, Product product, int quantity) throws Exception {
        body(admin.send("POST", "/api/inventory/entries", Map.of("productId", product.getId(), "quantity", quantity,
                "reason", "Stock de prueba"), token), 201);
    }

    private HttpResponse<String> edit(ApiBrowser admin, ApiBrowser.Csrf token, Product product, String price) throws Exception {
        return admin.send("PUT", "/api/products/" + product.getId(), Map.of("name", product.getName(), "categoryId",
                product.getCategory().getId(), "unitPrice", price, "minimumStock", 0), token);
    }

    private static Map<String, Number> item(Product product, int quantity) {
        return Map.of("productId", product.getId(), "quantity", quantity);
    }

    private HttpResponse<String> sale(ApiBrowser browser, ApiBrowser.Csrf token, List<? extends Map<String, ?>> items)
            throws Exception {
        return browser.send("POST", API, Map.of("items", items), token);
    }

    private JsonNode body(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        return json.readTree(response.body());
    }

    private void expect(HttpResponse<String> response, int status, String code) {
        assertThat(body(response, status).get("code").asString()).isEqualTo(code);
    }

    private record State(Product product, int stock, int lines) {
    }
}
