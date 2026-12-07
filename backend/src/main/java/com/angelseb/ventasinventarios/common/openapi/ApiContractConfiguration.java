package com.angelseb.ventasinventarios.common.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Configuration(proxyBeanMethods = false)
@Profile("api-docs")
class ApiContractConfiguration {

    private static final String JSON = "application/json";
    private static final String SESSION = "sessionCookie";
    private static final String CSRF = "csrfHeader";
    private static final String LOGIN = "/api/auth/login";
    private static final String LOGOUT = "/api/auth/logout";
    private static final Set<String> PUBLIC_READS = Set.of("/api/health", "/api/auth/csrf");
    private static final Set<String> HAS_LOCATION = Set.of("/api/categories", "/api/products", "/api/users",
            "/api/inventory/entries", "/api/inventory/adjustments");
    private static final String PRODUCT_SORT_FIELDS = "id, name, sku, unitPrice, stockQuantity, minimumStock, active";
    private static final Map<String, String> SORT_FIELDS = Map.of(
            "/api/categories", "id, name, active",
            "/api/products", PRODUCT_SORT_FIELDS,
            "/api/inventory/stock", PRODUCT_SORT_FIELDS,
            "/api/inventory/movements", "occurredAt, id, type, quantityDelta",
            "/api/sales", "soldAt, id, totalAmount");
    private static final Map<String, String> PARAMETERS = Map.ofEntries(
            Map.entry("id", "Identificador exacto y positivo."),
            Map.entry("page", "Página desde cero."),
            Map.entry("size", "Filas por página, entre 1 y 100."),
            Map.entry("search", "Búsqueda parcial por nombre y, en productos, también por SKU."),
            Map.entry("active", "Estado lógico del recurso."),
            Map.entry("categoryId", "Identificador de la categoría."),
            Map.entry("lowStock", "Solo productos activos de categorías activas cuyo stock alcanza o baja de su mínimo."),
            Map.entry("sellerId", "Identificador de vendedor. Filtro reservado a ADMIN."),
            Map.entry("userId", "Identificador del responsable del movimiento."),
            Map.entry("productId", "Identificador del producto."),
            Map.entry("type", "Tipo de movimiento."),
            Map.entry("from", "Primer día inclusivo en America/Lima (YYYY-MM-DD)."),
            Map.entry("to", "Último día inclusivo en America/Lima (YYYY-MM-DD)."));
    private static final Map<String, Object> WRITE_EXAMPLES = Map.of(
            "/api/categories", Map.of("name", "Papelería"),
            "/api/products", Map.of("sku", "P-007", "name", "Cuaderno", "categoryId", 1, "unitPrice", 4.50, "minimumStock", 2),
            "/api/users", Map.of("username", "vendedor_local", "password", "<contraseña>", "role", "VENDEDOR"),
            "/api/inventory/entries", Map.of("productId", 7, "quantity", 10, "reason", "Recepción"),
            "/api/inventory/adjustments", Map.of("productId", 7, "quantity", 1, "direction", "DECREASE", "reason", "Conteo físico"),
            "/api/sales", Map.of("items", List.of(Map.of("productId", 7, "quantity", 2))));

    @Bean
    OpenAPI inventoryApi() {
        var error = new ObjectSchema()
                .addProperty("code", new StringSchema())
                .addProperty("message", new StringSchema())
                .addProperty("fieldErrors", new MapSchema().additionalProperties(new StringSchema()));
        var components = new Components().addSchemas("ApiError", error)
                .addSecuritySchemes(SESSION, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.COOKIE).name("JSESSIONID")
                        .description("El navegador envía la cookie HttpOnly de la sesión existente. No copies la cookie a Swagger."))
                .addSecuritySchemes(CSRF, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER).name("X-CSRF-TOKEN")
                        .description("Obtén token en GET /api/auth/csrf usando la misma sesión. Renuévalo después del login o logout."));
        return new OpenAPI().components(components).servers(List.of(new Server().url("/")))
                .info(new Info().title("Sistema Web de Gestión de Ventas e Inventarios").version("0.1.0")
                        .description("API REST en JSON para usuarios, catálogo, inventario, ventas y dashboard. "
                                + "Los importes de respuesta se expresan como cadenas decimales en PEN y los días del negocio en America/Lima. "
                                + "Ante un resultado incierto de POST /api/sales, consulta el historial antes de considerar otra solicitud."))
                .tags(List.of(new Tag().name("Estado"), new Tag().name("Autenticación"), new Tag().name("Usuarios"),
                        new Tag().name("Categorías"), new Tag().name("Productos"), new Tag().name("Inventario"),
                        new Tag().name("Ventas"), new Tag().name("Dashboard")));
    }

    @Bean
    OpenApiCustomizer describeApiContract() {
        return api -> {
            addAuthenticationFilters(api);
            api.getPaths().forEach((path, item) -> item.readOperationsMap()
                    .forEach((method, operation) -> describe(path, method, operation)));
        };
    }

    private static void addAuthenticationFilters(OpenAPI api) {
        var credentials = new ObjectSchema().addProperty("username", new StringSchema())
                .addProperty("password", new StringSchema().format("password")).required(List.of("username", "password"));
        var login = new Operation().operationId("login").summary("Iniciar sesión")
                .requestBody(new RequestBody().required(true).content(new Content().addMediaType(
                        "application/x-www-form-urlencoded", new MediaType().schema(credentials))))
                .responses(new ApiResponses().addApiResponse("200", new ApiResponse()
                        .description("Sesión iniciada. El identificador de sesión y el token CSRF anterior se renuevan.")
                        .content(json(new Schema<>().$ref("#/components/schemas/SessionIdentity")))));
        var logout = new Operation().operationId("logout").summary("Cerrar sesión")
                .responses(new ApiResponses().addApiResponse("200", new ApiResponse().description("Sesión cerrada.")
                        .content(json(new ObjectSchema().addProperty("status", new StringSchema().example("LOGGED_OUT"))))));
        api.path(LOGIN, new PathItem().post(login));
        api.path(LOGOUT, new PathItem().post(logout));
    }

    private static void describe(String path, PathItem.HttpMethod method, Operation operation) {
        boolean write = method != PathItem.HttpMethod.GET;
        boolean login = path.equals(LOGIN);
        boolean logout = path.equals(LOGOUT);
        boolean publicRead = PUBLIC_READS.contains(path);
        boolean adminOnly = path.startsWith("/api/users") || path.startsWith("/api/inventory")
                || (write && (path.startsWith("/api/categories") || path.startsWith("/api/products")));
        operation.setTags(List.of(module(path)));
        if (operation.getSummary() == null) {
            operation.setSummary(operationTitle(path, method));
        }
        String access = publicRead ? "Acceso público."
                : login ? "Requiere el token CSRF de una sesión anónima o existente."
                : adminOnly ? "Requiere una sesión ADMIN."
                : "Requiere una sesión ADMIN o VENDEDOR. El backend aplica el alcance de datos del rol.";
        if (write && !login) {
            access += " Requiere el token CSRF vigente.";
        }
        if (!write && (path.startsWith("/api/categories") || path.startsWith("/api/products"))) {
            access += " VENDEDOR solo ve el catálogo activo.";
        }
        if (!write && (path.startsWith("/api/sales") || path.startsWith("/api/dashboard"))) {
            access += " VENDEDOR solo ve sus propias ventas. Los indicadores de catálogo son comunes.";
        }
        operation.setDescription(access);
        var requirement = new SecurityRequirement();
        if (!publicRead && !login) requirement.addList(SESSION);
        if (write) requirement.addList(CSRF);
        operation.setSecurity(requirement.isEmpty() ? List.of() : List.of(requirement));
        if (operation.getParameters() != null) {
            operation.getParameters().forEach(parameter -> {
                if ("sort".equals(parameter.getName()) && SORT_FIELDS.containsKey(path)) {
                    parameter.setDescription("Orden con formato campo,asc o campo,desc. Campos: " + SORT_FIELDS.get(path) + ".");
                } else if (PARAMETERS.containsKey(parameter.getName())) {
                    parameter.setDescription(PARAMETERS.get(parameter.getName()));
                }
            });
        }
        var responses = operation.getResponses();
        if (method == PathItem.HttpMethod.POST && HAS_LOCATION.contains(path)) {
            var created = responses.get("201");
            if (created == null) created = responses.remove("200");
            if (created == null) created = new ApiResponse();
            created.setDescription("Recurso creado.");
            created.addHeaderObject("Location", new Header().description("Ruta del recurso creado.").schema(new StringSchema()));
            responses.addApiResponse("201", created);
        }
        if (!publicRead) {
            responses.addApiResponse("401", error(login ? "Credenciales inválidas." : "Sesión ausente, vencida o revocada."));
            responses.addApiResponse("403", error("Permisos insuficientes o token CSRF ausente o inválido, según la operación."));
        }
        if (!publicRead && !login && !logout
                && (write || (operation.getParameters() != null && !operation.getParameters().isEmpty()))) {
            responses.addApiResponse("400", error("Campos, parámetros o formato inválidos."));
        }
        if (path.contains("{") || (write && (path.equals("/api/products") || path.startsWith("/api/inventory") || path.equals("/api/sales")))) {
            responses.addApiResponse("404", error("Recurso inexistente o fuera del alcance de la sesión."));
        }
        if (write && !login && !logout) {
            responses.addApiResponse("409", error("Conflicto de negocio, por ejemplo duplicados, estado inválido o stock insuficiente."));
            responses.addApiResponse("503", error("El recurso está ocupado o la transacción fue abortada por un bloqueo."));
        }
        responses.addApiResponse("500", error("Error interno."));
        if (method == PathItem.HttpMethod.POST && operation.getRequestBody() != null && WRITE_EXAMPLES.containsKey(path)) {
            var media = operation.getRequestBody().getContent().get(JSON);
            if (media != null) media.setExample(WRITE_EXAMPLES.get(path));
        }
    }

    private static String module(String path) {
        return switch (path.split("/")[2]) {
            case "health" -> "Estado";
            case "auth" -> "Autenticación";
            case "users" -> "Usuarios";
            case "categories" -> "Categorías";
            case "products" -> "Productos";
            case "inventory" -> "Inventario";
            case "sales" -> "Ventas";
            case "dashboard" -> "Dashboard";
            default -> "API";
        };
    }

    private static String operationTitle(String path, PathItem.HttpMethod method) {
        return switch (path) {
            case "/api/health" -> "Comprobar disponibilidad";
            case "/api/auth/csrf" -> "Obtener token CSRF";
            case "/api/auth/me" -> "Consultar la sesión";
            case "/api/inventory/stock" -> "Consultar existencias";
            case "/api/inventory/entries" -> "Registrar entrada";
            case "/api/inventory/adjustments" -> "Registrar ajuste";
            case "/api/dashboard/summary" -> "Consultar indicadores del día";
            case "/api/dashboard/sales-trend" -> "Consultar ventas de los últimos siete días";
            case "/api/dashboard/recent-sales" -> "Consultar cinco ventas recientes";
            default -> switch (method) {
                case GET -> path.contains("{") ? "Consultar detalle" : "Consultar listado";
                case POST -> path.equals("/api/sales") ? "Confirmar venta" : "Registrar";
                case PUT -> "Editar";
                case PATCH -> "Cambiar estado";
                default -> "Operación";
            };
        };
    }

    private static ApiResponse error(String description) {
        return new ApiResponse().description(description).content(json(new Schema<>().$ref("#/components/schemas/ApiError")));
    }

    private static Content json(Schema<?> schema) {
        return new Content().addMediaType(JSON, new MediaType().schema(schema));
    }
}
