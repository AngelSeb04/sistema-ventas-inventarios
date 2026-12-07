package com.angelseb.ventasinventarios.demo;

import com.angelseb.ventasinventarios.common.time.BusinessDates;
import com.angelseb.ventasinventarios.inventory.entity.MovementType;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;

final class DemoDataset {

    private static final List<String> CATEGORIES = List.of(
            "Periféricos", "Monitores", "Almacenamiento", "Audio", "Redes y conectividad", "Accesorios");
    private static final List<String> SELLERS = List.of(
            "demo.vendedor1", "demo.vendedor2", "demo.vendedor3", "demo.vendedor4");
    private static final int SALES = 300;
    private static final int DAYS = 90;
    private static final int TODAY_SALES = 5;
    private static final String CATALOG = """
            Teclado USB compacto|49.90
            Mouse óptico USB|34.90
            Teclado mecánico TKL|189.90
            Mouse inalámbrico silencioso|69.90
            Teclado numérico USB|39.90
            Mouse ergonómico vertical|109.90
            Webcam Full HD con micrófono|124.90
            Gamepad USB para PC|89.90
            Teclado inalámbrico multidispositivo|139.90
            Mouse láser recargable|119.90
            Monitor IPS 22 pulgadas Full HD|389.90
            Monitor IPS 24 pulgadas 100 Hz|479.90
            Monitor VA 27 pulgadas Full HD|589.90
            Monitor IPS 27 pulgadas QHD|899.90
            Monitor VA curvo 27 pulgadas 165 Hz|799.90
            Monitor portátil 15.6 pulgadas USB-C|629.90
            Monitor IPS 24 pulgadas con pivote|619.90
            Monitor ultrapanorámico 29 pulgadas|949.90
            Monitor IPS 27 pulgadas 4K|1299.90
            Monitor VA 24 pulgadas 75 Hz|419.90
            Memoria USB 32 GB|24.90
            Memoria USB 64 GB|37.90
            Memoria USB-C dual 128 GB|69.90
            Tarjeta microSD 128 GB con adaptador|59.90
            SSD SATA 480 GB|129.90
            SSD NVMe 500 GB|169.90
            SSD NVMe 1 TB|259.90
            Disco duro externo 1 TB|239.90
            Disco duro externo 2 TB|329.90
            Gabinete USB-C para SSD NVMe|79.90
            Audífonos con micrófono de 3.5 mm|49.90
            Audífonos USB para oficina|79.90
            Audífonos Bluetooth plegables|109.90
            Audífonos inalámbricos tipo TWS|89.90
            Parlantes USB estéreo|69.90
            Barra de sonido compacta para PC|119.90
            Micrófono USB de escritorio|149.90
            Parlante Bluetooth portátil|139.90
            Adaptador de audio USB|29.90
            Audífonos cerrados para monitoreo|179.90
            Cable de red Cat 6 de 2 m|12.90
            Cable de red Cat 6 de 10 m|29.90
            Adaptador Wi-Fi USB de doble banda|59.90
            Adaptador USB-C a Ethernet Gigabit|79.90
            Switch Gigabit de 5 puertos|94.90
            Switch Gigabit de 8 puertos|129.90
            Router Wi-Fi 6 AX1800|239.90
            Extensor Wi-Fi de doble banda|129.90
            Adaptador Bluetooth USB 5.0|34.90
            Kit de red mesh de dos unidades|459.90
            Cable HDMI de 2 m|24.90
            Cable USB-C de 100 W y 2 m|39.90
            Adaptador USB-C a HDMI|69.90
            Hub USB de 4 puertos|57.90
            Base para portátil de aluminio|84.90
            Soporte para un monitor de 17 a 32 pulgadas|129.90
            Alfombrilla de escritorio XL|39.90
            Funda acolchada para portátil de 15.6 pulgadas|54.90
            Cargador USB-C GaN de 65 W|129.90
            Kit de limpieza para pantallas|19.90
            """;

    private final Connection connection;
    private final Random random;
    private final Instant asOf;
    private final List<Stock> products = new ArrayList<>();
    private final List<Long> sellers = new ArrayList<>();
    private long admin;

    DemoDataset(Connection connection, long seed, Instant asOf) {
        this.connection = connection;
        this.random = new Random(seed);
        this.asOf = asOf;
    }

    void generate(BCryptPasswordEncoder encoder, String adminPassword, String sellerPassword) throws SQLException {
        LocalDate today = LocalDate.ofInstant(asOf, BusinessDates.ZONE);
        LocalDate firstDay = today.minusDays(DAYS - 1);
        Instant opening = BusinessDates.startOfDay(firstDay);
        admin = account("demo.admin", encoder.encode(adminPassword), UserRole.ADMIN, opening);
        for (String seller : SELLERS) {
            sellers.add(account(seller, encoder.encode(sellerPassword), UserRole.VENDEDOR, opening));
        }

        List<Long> categoryIds = new ArrayList<>();
        for (String category : CATEGORIES) {
            categoryIds.add(insert("INSERT INTO categories(name) VALUES (?) RETURNING id", category));
        }
        var specifications = CATALOG.lines().toList();
        for (int i = 0; i < specifications.size(); i++) {
            String[] specification = specifications.get(i).split("\\|");
            BigDecimal price = new BigDecimal(specification[1]);
            int minimum = random.nextInt(3, 8);
            long id = insert("""
                    INSERT INTO products(category_id, sku, name, unit_price, minimum_stock)
                    VALUES (?, ?, ?, ?, ?) RETURNING id
                    """, categoryIds.get(i / 10), String.format(Locale.ROOT, "DEMO-%03d", i + 1),
                    specification[0], price, minimum);
            var stock = new Stock(id, price, minimum);
            products.add(stock);
            move(stock, admin, null, MovementType.ENTRY, random.nextInt(14, 36), opening, "Inventario inicial");
        }

        var extraDays = new ArrayList<Integer>();
        for (int i = 0; i < DAYS - 1; i++) extraDays.add(i);
        Collections.shuffle(extraDays, random);
        var fourthSaleDays = extraDays.subList(0, SALES - TODAY_SALES - (DAYS - 1) * 3);
        for (int i = 0; i < DAYS; i++) {
            LocalDate date = firstDay.plusDays(i);
            boolean isToday = i == DAYS - 1;
            int count = isToday ? TODAY_SALES : (fourthSaleDays.contains(i) ? 4 : 3);
            Instant start = date.atTime(10, 0).atZone(BusinessDates.ZONE).toInstant();
            Instant end = date.atTime(19, 0).atZone(BusinessDates.ZONE).toInstant();
            if (isToday && asOf.isBefore(end)) {
                end = asOf;
                if (start.isAfter(end)) start = BusinessDates.startOfDay(date);
            }
            for (int slot = 0; slot < count; slot++) {
                long span = end.getEpochSecond() - start.getEpochSecond();
                Instant saleTime = start.plusSeconds(span * (slot + 1) / (count + 1));
                int seller = isToday && slot < sellers.size() ? slot : random.nextInt(sellers.size());
                sale(sellers.get(seller), saleTime);
            }
            if (i % 12 == 0) {
                Stock stock = products.get(random.nextInt(products.size()));
                move(stock, admin, null, MovementType.ADJUSTMENT, 1, end, "Reconteo de unidades en almacén");
            }
        }
        closeCatalog();
    }

    private long account(String username, String hash, UserRole role, Instant opening) throws SQLException {
        return insert("""
                INSERT INTO users(username, password_hash, role, created_at) VALUES (?, ?, ?, ?) RETURNING id
                """, username, hash, role.name(), opening.atOffset(ZoneOffset.UTC));
    }

    private void sale(long seller, Instant saleTime) throws SQLException {
        var items = new LinkedHashMap<Stock, Integer>();
        int lineCount = random.nextInt(100) < 55 ? 1 : random.nextInt(2, 5);
        while (items.size() < lineCount) {
            Stock stock = products.get(random.nextInt(products.size()));
            int quantity = stock.price.compareTo(new BigDecimal("300.00")) < 0 ? random.nextInt(1, 4) : 1;
            items.putIfAbsent(stock, quantity);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (var line : items.entrySet()) {
            total = total.add(line.getKey().price.multiply(BigDecimal.valueOf(line.getValue())));
        }
        long saleId = insert("""
                INSERT INTO sales(user_id, sold_at, total_amount) VALUES (?, ?, ?) RETURNING id
                """, seller, saleTime.atOffset(ZoneOffset.UTC), total);
        for (var line : items.entrySet()) {
            Stock stock = line.getKey();
            int quantity = line.getValue();
            if (stock.balance < quantity) {
                move(stock, admin, null, MovementType.ENTRY, random.nextInt(10, 23), saleTime, "Reposición de proveedor");
            }
            long itemId = insert("""
                    INSERT INTO sale_items(sale_id, product_id, quantity, unit_price, line_total)
                    VALUES (?, ?, ?, ?, ?) RETURNING id
                    """, saleId, stock.id, quantity, stock.price, stock.price.multiply(BigDecimal.valueOf(quantity)));
            move(stock, seller, itemId, MovementType.SALE, -quantity, saleTime, null);
        }
    }

    private void closeCatalog() throws SQLException {
        for (int i = 0; i < products.size(); i++) {
            Stock stock = products.get(i);
            // Closing count leaves a mix of available, low and out-of-stock items.
            int target = switch (i % 10) {
                case 0 -> 0;
                case 1 -> stock.minimum;
                case 2 -> stock.minimum + 10;
                default -> stock.balance;
            };
            if (target != stock.balance) {
                move(stock, admin, null, MovementType.ADJUSTMENT, target - stock.balance, asOf,
                        "Regularización por conteo de cierre");
            }
            // Apply catalogue changes after sales, preserving the amounts already recorded.
            BigDecimal currentPrice = i % 8 == 0 ? stock.price.add(new BigDecimal("5.00")) : stock.price;
            boolean active = i % 15 != 14;
            execute("UPDATE products SET stock_quantity = ?, unit_price = ?, active = ? WHERE id = ?",
                    stock.balance, currentPrice, active, stock.id);
        }
    }

    private void move(Stock stock, long user, Long item, MovementType type, int delta, Instant at, String reason)
            throws SQLException {
        int next = Math.addExact(stock.balance, delta);
        if (next < 0) throw new IllegalStateException("El saldo cronológico de un producto es negativo.");
        execute("""
                INSERT INTO inventory_movements(product_id, user_id, sale_item_id, type, quantity_delta, occurred_at, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, stock.id, user, item, type.name(), delta, at.atOffset(ZoneOffset.UTC), reason);
        stock.balance = next;
    }

    private long insert(String sql, Object... args) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            try (var rows = statement.executeQuery()) {
                rows.next();
                return rows.getLong(1);
            }
        }
    }

    private void execute(String sql, Object... args) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            statement.executeUpdate();
        }
    }

    String verify() throws SQLException {
        try (var source = DemoDataset.class.getResourceAsStream("/demo/verify.sql")) {
            if (source == null) throw new IllegalStateException("Falta la consulta de verificación de la demo.");
            String sql = new String(source.readAllBytes(), StandardCharsets.UTF_8);
            try (var statement = connection.prepareStatement(sql)) {
                LocalDate today = LocalDate.ofInstant(asOf, BusinessDates.ZONE);
                statement.setObject(1, BusinessDates.startOfDay(today.minusDays(DAYS - 1)).atOffset(ZoneOffset.UTC));
                statement.setObject(2, asOf.atOffset(ZoneOffset.UTC));
                statement.setObject(3, BusinessDates.startOfDay(today).atOffset(ZoneOffset.UTC));
                try (var result = statement.executeQuery()) {
                    result.next();
                    String failure = result.getString("failure");
                    if (failure != null) throw new IllegalStateException("Invariantes incumplidas: " + failure);
                    return result.getString("counts");
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo leer la consulta de verificación de la demo.");
        }
    }

    private static final class Stock {
        private final long id;
        private final BigDecimal price;
        private final int minimum;
        private int balance;

        private Stock(long id, BigDecimal price, int minimum) {
            this.id = id;
            this.price = price;
            this.minimum = minimum;
        }
    }
}
