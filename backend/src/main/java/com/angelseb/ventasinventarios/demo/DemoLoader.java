package com.angelseb.ventasinventarios.demo;

import com.angelseb.ventasinventarios.common.error.ApiException;
import com.angelseb.ventasinventarios.security.PasswordPolicy;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Standalone entry point. The normal application never invokes it. */
public final class DemoLoader {

    private static final List<String> TABLES = List.of(
            "users", "categories", "products", "sales", "sale_items", "inventory_movements");

    private DemoLoader() {
    }

    public static void main(String[] args) {
        try {
            if (args.length != 1 || !args[0].equals("--load-demo")) {
                throw new IllegalArgumentException("La carga requiere el argumento explícito --load-demo.");
            }
            load();
        } catch (IllegalArgumentException | IllegalStateException | ApiException ex) {
            System.err.println("Carga demo cancelada. " + ex.getMessage());
            System.exit(1);
        } catch (SQLException ex) {
            System.err.println("Carga demo cancelada. Revisa la conexión y los permisos de la base demo (SQLSTATE "
                    + ex.getSQLState() + ").");
            System.exit(1);
        } catch (FlywayException ex) {
            System.err.println("Carga demo cancelada. Flyway no pudo preparar o validar el esquema.");
            System.exit(1);
        }
    }

    private static void load() throws SQLException {
        String url = required("DEMO_DB_URL");
        if (!url.matches("jdbc:postgresql://(?:localhost|127\\.0\\.0\\.1)(?::[0-9]{1,5})?/ventas_inventarios_demo")) {
            throw new IllegalArgumentException("Usa una conexión local a ventas_inventarios_demo, sin parámetros en la URL.");
        }
        String user = required("DEMO_DB_USER");
        String databasePassword = required("DEMO_DB_PASSWORD");
        String adminPassword = required("DEMO_ADMIN_PASSWORD");
        String sellerPassword = required("DEMO_SELLER_PASSWORD");
        PasswordPolicy.validate(adminPassword);
        PasswordPolicy.validate(sellerPassword);
        if (adminPassword.equals(sellerPassword)) {
            throw new IllegalArgumentException("Usa contraseñas distintas para ADMIN y VENDEDOR.");
        }
        long seed = seed();
        Instant asOf = asOf();
        var encoder = new BCryptPasswordEncoder();

        // Keep the advisory lock on this connection while Flyway uses its own connection.
        try (Connection connection = DriverManager.getConnection(url, user, databasePassword);
                var statement = connection.createStatement()) {
            try (var result = statement.executeQuery("""
                    SELECT current_database(), pg_try_advisory_lock(918254, 1)
                    """)) {
                result.next();
                if (!"ventas_inventarios_demo".equals(result.getString(1)) || !result.getBoolean(2)) {
                    throw new IllegalStateException("La base no es la esperada o ya hay una carga en ejecución.");
                }
            }
            statement.execute("SET search_path TO public");
            checkEmpty(connection);
            Flyway.configure().dataSource(url, user, databasePassword).schemas("public")
                    .locations("classpath:db/migration").cleanDisabled(true).load().migrate();

            connection.setAutoCommit(false);
            try {
                statement.execute("SET LOCAL lock_timeout = '5s'");
                statement.execute("LOCK TABLE " + String.join(", ", TABLES) + " IN SHARE ROW EXCLUSIVE MODE");
                checkEmpty(connection);
                var data = new DemoDataset(connection, seed, asOf);
                data.generate(encoder, adminPassword, sellerPassword);
                var counts = data.verify();
                connection.commit();
                System.out.printf("Demo cargada. Semilla %d, corte %s. %s%n", seed, asOf, counts);
            } catch (RuntimeException | SQLException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private static void checkEmpty(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT EXISTS (
                            SELECT 1 FROM pg_catalog.pg_namespace
                            WHERE nspname NOT IN ('public', 'information_schema', 'pg_catalog', 'pg_toast')
                              AND nspname !~ '^pg_(toast_)?temp_[0-9]+$'
                        )
                        """)) {
            result.next();
            if (result.getBoolean(1)) {
                throw new IllegalStateException("La base contiene esquemas ajenos a la aplicación.");
            }
        }
        try (var statement = connection.createStatement();
                var tables = statement.executeQuery("""
                        SELECT c.relname
                        FROM pg_catalog.pg_class c
                        JOIN pg_catalog.pg_namespace n ON n.oid = c.relnamespace
                        WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p', 'f', 'm', 'v')
                        """)) {
            while (tables.next()) {
                String table = tables.getString(1);
                if ("flyway_schema_history".equals(table)) continue;
                if (!TABLES.contains(table)) {
                    throw new IllegalStateException("El esquema contiene tablas ajenas a la aplicación.");
                }
                try (var rows = connection.createStatement();
                        var existing = rows.executeQuery("SELECT EXISTS (SELECT 1 FROM public." + table + ")")) {
                    existing.next();
                    if (existing.getBoolean(1)) {
                        throw new IllegalStateException("La base demo ya contiene datos. Se conservaron todas las filas.");
                    }
                }
            }
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Define la variable " + name + ".");
        }
        return value;
    }

    private static long seed() {
        try {
            String configured = System.getenv("DEMO_SEED");
            return configured == null ? 20261207L : Long.parseLong(configured);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("DEMO_SEED debe ser un entero de 64 bits.");
        }
    }

    private static Instant asOf() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        String configured = System.getenv("DEMO_AS_OF");
        if (configured == null) return now;
        try {
            Instant asOf = Instant.parse(configured).truncatedTo(ChronoUnit.SECONDS);
            if (asOf.isAfter(now) || asOf.isBefore(Instant.parse("2000-01-01T00:00:00Z"))) {
                throw new IllegalArgumentException("DEMO_AS_OF debe estar entre el año 2000 y el instante actual.");
            }
            return asOf;
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("DEMO_AS_OF debe ser un instante ISO 8601 en UTC.");
        }
    }
}
