package com.angelseb.ventasinventarios.persistence;

import com.angelseb.ventasinventarios.catalog.entity.Category;
import com.angelseb.ventasinventarios.catalog.entity.Product;
import com.angelseb.ventasinventarios.catalog.repository.CategoryRepository;
import com.angelseb.ventasinventarios.catalog.repository.ProductRepository;
import com.angelseb.ventasinventarios.inventory.entity.InventoryMovement;
import com.angelseb.ventasinventarios.inventory.entity.MovementType;
import com.angelseb.ventasinventarios.inventory.repository.InventoryMovementRepository;
import com.angelseb.ventasinventarios.sales.entity.Sale;
import com.angelseb.ventasinventarios.sales.entity.SaleItem;
import com.angelseb.ventasinventarios.sales.repository.SaleItemRepository;
import com.angelseb.ventasinventarios.sales.repository.SaleRepository;
import com.angelseb.ventasinventarios.users.entity.User;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import com.angelseb.ventasinventarios.users.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@EnabledIfSystemProperty(named = "persistence.tests", matches = "true")
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
@AutoConfigureMockMvc
@Transactional
class PostgresPersistenceTest {

    private static final Instant SOLD_AT = Instant.parse("2026-01-10T15:00:00Z");
    private static final BigDecimal SALE_PRICE = new BigDecimal("12.50");
    private static final BigDecimal SALE_TOTAL = new BigDecimal("25.00");

    @DynamicPropertySource
    static void useTestDatabase(DynamicPropertyRegistry properties) {
        int port = Integer.parseInt(System.getProperty("persistence.test.port", "5432"));
        String testUrl = "jdbc:postgresql://127.0.0.1:" + port + "/ventas_inventarios_test";
        properties.add("spring.datasource.url", () -> testUrl);
        properties.add("spring.flyway.url", () -> testUrl);
        properties.add("spring.flyway.user", () -> "${spring.datasource.username}");
        properties.add("spring.flyway.password", () -> "${spring.datasource.password}");
        properties.add("spring.flyway.enabled", () -> true);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired private UserRepository users;
    @Autowired private CategoryRepository categories;
    @Autowired private ProductRepository products;
    @Autowired private SaleRepository sales;
    @Autowired private SaleItemRepository saleItems;
    @Autowired private InventoryMovementRepository inventory;
    @Autowired private EntityManager entities;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;

    @Test
    void migratesAndValidatesTheDedicatedPostgresSchema() {
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("ventas_inventarios_test");
        assertThat(jdbc.queryForObject("select current_setting('server_version_num')::int / 10000", Integer.class))
                .isEqualTo(17);
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version = '1' and success", Long.class))
                .isEqualTo(1L);
        assertThat(jdbc.queryForList("""
                select table_name from information_schema.columns
                where table_schema = 'public' and column_name = 'id' and is_identity = 'YES'
                """, String.class)).containsExactlyInAnyOrder(
                "users", "categories", "products", "sales", "sale_items", "inventory_movements");
        assertThat(jdbc.queryForList("select indexname from pg_indexes where schemaname = 'public'", String.class))
                .contains("ux_categories_name_lower", "ix_products_category", "ix_sales_sold_at",
                        "ix_sales_user_sold_at", "ix_sale_items_product", "ix_inventory_movements_product_occurred_at",
                        "ix_inventory_movements_occurred_at", "ix_inventory_movements_user");
        assertThat(jdbc.queryForList("""
                select constraint_name from information_schema.table_constraints
                where table_schema = 'public' and constraint_type = 'FOREIGN KEY'
                """, String.class)).containsExactlyInAnyOrder(
                "fk_products_category", "fk_sales_user", "fk_sale_items_sale", "fk_sale_items_product",
                "fk_inventory_movements_product", "fk_inventory_movements_user", "fk_inventory_movements_sale_item_product");
    }

    @Test
    void persistsAllSixEntitiesAndPreservesHistoricalPrice() {
        var rows = persistSaleAndMovement();
        rows.product().changeUnitPrice(new BigDecimal("19.90"));
        rows.product().deactivate();
        entities.flush();
        entities.clear();

        var movement = inventory.findById(rows.movement().getId()).orElseThrow();
        var item = movement.getSaleItem();
        var product = item.getProduct();
        assertThat(movement.getQuantityDelta()).isEqualTo(-2);
        assertThat(movement.getType()).isEqualTo(MovementType.SALE);
        assertThat(movement.getOccurredAt()).isEqualTo(SOLD_AT);
        assertThat(movement.getUser().getRole()).isEqualTo(UserRole.VENDEDOR);
        assertThat(movement.getUser().getId()).isEqualTo(item.getSale().getUser().getId());
        assertThat(item.getSale().getSoldAt()).isEqualTo(SOLD_AT);
        assertThat(item.getSale().getTotalAmount()).isEqualByComparingTo(SALE_TOTAL);
        assertThat(item.getQuantity()).isEqualTo(2);
        assertThat(item.getUnitPrice()).isEqualByComparingTo(SALE_PRICE);
        assertThat(item.getLineTotal()).isEqualByComparingTo(SALE_TOTAL);
        assertThat(product.getUnitPrice()).isEqualByComparingTo("19.90");
        assertThat(product.isActive()).isFalse();
        assertThat(product.getStockQuantity()).isEqualTo(3);
        assertThat(product.getCategory().getId()).isEqualTo(rows.product().getCategory().getId());
        assertThat(jdbc.queryForObject("select sum(quantity_delta) from inventory_movements where product_id = ?",
                Long.class, product.getId())).isEqualTo(3L);
    }

    @Test
    void rejectsInvalidStockAmountsRolesAndDuplicateIdentifiers() {
        var rows = persistSaleAndMovement();
        var product = rows.product();
        var item = rows.item();
        assertRejected("23514", "update products set stock_quantity = -1 where id = ?", product.getId());
        assertRejected("23514", "update products set unit_price = 'NaN' where id = ?", product.getId());
        assertRejected("23514", "update sales set total_amount = 0 where id = ?", item.getSale().getId());
        assertRejected("23514", "update sale_items set quantity = 0 where id = ?", item.getId());
        assertRejected("23514", "update sale_items set line_total = 1 where id = ?", item.getId());
        assertRejected("23514", "update users set role = 'GESTOR' where id = ?", rows.movement().getUser().getId());
        assertRejected("23505", "insert into categories (name) values (lower(?))", product.getCategory().getName());
        assertRejected("23505", """
                insert into products (category_id, sku, name, unit_price) values (?, ?, 'Prueba', 1)
                """, product.getCategory().getId(), product.getSku());
        assertRejected("23505", """
                insert into sale_items (sale_id, product_id, quantity, unit_price, line_total) values (?, ?, 2, 1, 2)
                """, item.getSale().getId(), product.getId());
    }

    @Test
    void enforcesReferencesAndValidMovementShapes() {
        var rows = persistSaleAndMovement();
        var movement = rows.movement();
        Long productId = rows.product().getId();
        Long userId = movement.getUser().getId();
        var other = products.save(new Product(rows.product().getCategory(), "alt-" + UUID.randomUUID(), "Otro", SALE_PRICE, 0));
        assertRejected("23503", "delete from products where id = ?", productId);
        assertRejected("23503", "update inventory_movements set product_id = ? where id = ?", other.getId(), movement.getId());
        assertRejected("23514", "update inventory_movements set sale_item_id = null where id = ?", movement.getId());
        assertRejected("23514", "update inventory_movements set quantity_delta = 1 where id = ?", movement.getId());
        assertRejected("23505", """
                insert into inventory_movements (product_id, user_id, sale_item_id, type, quantity_delta, occurred_at)
                values (?, ?, ?, 'SALE', -2, now())
                """, productId, userId, rows.item().getId());
        assertRejected("23514", """
                insert into inventory_movements (product_id, user_id, type, quantity_delta, occurred_at, reason)
                values (?, ?, 'ADJUSTMENT', -1, now(), '   ')
                """, productId, userId);
        assertRejected("23514", """
                insert into inventory_movements (product_id, user_id, type, quantity_delta, occurred_at, reason)
                values (?, ?, 'ENTRY', -1, now(), 'Prueba')
                """, productId, userId);
        assertRejected("23514", """
                insert into inventory_movements (product_id, user_id, type, quantity_delta, occurred_at, reason)
                values (?, ?, 'ADJUSTMENT', -2147483648, now(), 'Prueba')
                """, productId, userId);
    }

    @Test
    void healthRemainsPublicWithPostgresEnabled() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private PersistedSale persistSaleAndMovement() {
        String suffix = UUID.randomUUID().toString();
        var user = users.save(new User("  Test-" + suffix + "  ", "hash-sintetico", UserRole.VENDEDOR, SOLD_AT));
        var category = categories.save(new Category("  Prueba " + suffix + "  "));
        var product = products.save(new Product(category, "  it-" + suffix + "  ", "Prueba", SALE_PRICE, 1));
        assertThat(product.getStockQuantity()).isZero();
        inventory.save(new InventoryMovement(product, user, null, MovementType.ENTRY, 5, SOLD_AT.minusSeconds(1), "Prueba"));
        var sale = sales.save(new Sale(user, SOLD_AT, SALE_TOTAL));
        var item = saleItems.save(new SaleItem(sale, product, 2, SALE_PRICE, SALE_TOTAL));
        var movement = inventory.save(new InventoryMovement(product, user, item, MovementType.SALE, -2, SOLD_AT, null));
        jdbc.update("update products set stock_quantity = 3 where id = ?", product.getId());
        entities.refresh(product);
        return new PersistedSale(product, item, movement);
    }

    private void assertRejected(String sqlState, String sql, Object... arguments) {
        jdbc.execute((ConnectionCallback<Void>) connection -> {
            // PostgreSQL aborts the transaction on an SQL error. A savepoint keeps the test fixture usable.
            var savepoint = connection.setSavepoint();
            try (var statement = connection.prepareStatement(sql)) {
                for (int position = 0; position < arguments.length; position++) {
                    statement.setObject(position + 1, arguments[position]);
                }
                assertThatThrownBy(statement::executeUpdate).isInstanceOfSatisfying(SQLException.class,
                        error -> assertThat(error.getSQLState()).isEqualTo(sqlState));
            } finally {
                connection.rollback(savepoint);
                connection.releaseSavepoint(savepoint);
            }
            return null;
        });
    }

    private record PersistedSale(Product product, SaleItem item, InventoryMovement movement) {
    }
}
