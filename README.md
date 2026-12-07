# Sistema Web de Gestión de Ventas e Inventarios

Proyecto de portafolio que centralizará las ventas, el catálogo de productos y el inventario de un pequeño negocio simulado. El objetivo es que cada venta confirmada descuente las existencias y deje un historial verificable de los importes y movimientos. Se utilizarán datos sintéticos y la moneda será el sol peruano (PEN).

## Alcance

El sistema incluirá un dashboard, gestión de productos y categorías, registro de ventas, control de inventario, historial de ventas y acceso para usuarios con roles `ADMIN` y `VENDEDOR`. El diseño contempla un solo almacén. Quedan fuera del alcance la facturación electrónica, la integración con SUNAT, las devoluciones y las pasarelas de pago.

Como proyecto de portafolio, la prioridad es demostrar la integridad de las ventas y del inventario, el control de concurrencia, la seguridad y las pruebas automatizadas. El dashboard complementará el flujo con indicadores básicos.

## Tecnologías

| Área | Tecnologías |
| --- | --- |
| Backend | Java 21.0.7, Maven 3.9.10 mediante Wrapper 3.3.4, Spring Boot y Spring Data JPA 4.2.0, Spring Security 7.2.0, Hibernate ORM 7.4.15.Final, Hibernate Validator 9.1.6.Final, Springdoc OpenAPI 3.2.1 y JUnit 6.1.3 |
| Frontend | Node.js 22.15.1, npm 10.9.2, React 19.3.1, TypeScript 5.9.3, Vite 8.4.1, Tailwind CSS 4.3.5 y ESLint 10.16.0 |
| Datos | PostgreSQL 17.5, controlador JDBC 42.7.14 y Flyway 12.11.0 con soporte para PostgreSQL |
| Desarrollo y control de versiones | Windows, Visual Studio Code, Git y GitHub |
| Integración continua | GitHub Actions para compilar y ejecutar pruebas en la fase final |

El diseño propone un monolito modular por capas. El frontend se comunicará con el backend por una API REST con JSON. El backend concentrará las reglas de negocio, los permisos y las transacciones de PostgreSQL.

Docker, Testcontainers y el despliegue en la nube quedan como opciones para una evaluación posterior.

## Estructura del proyecto

| Ruta | Contenido previsto |
| --- | --- |
| `backend/` | Aplicación Spring Boot en `com.angelseb.ventasinventarios`, Maven Wrapper, migraciones Flyway, autenticación por sesión, API de usuarios y pruebas. |
| `frontend/` | Aplicación React con TypeScript, cliente en `src/api/` y pantalla temporal en `src/features/health/`. |
| `database/` | Recursos auxiliares de base de datos. Las migraciones de Flyway se integrarán en `backend/`. |
| `docs/` | Documentación de requisitos y diseño técnico. |

- [Requisitos y matriz de permisos](docs/01_requisitos.md)
- [Reglas de negocio](docs/02_reglas_negocio.md)
- [Arquitectura](docs/03_arquitectura.md)
- [Modelo de datos y diagrama entidad-relación](docs/04_modelo_datos.md)

## Instalación y comprobaciones en Windows

Desde `backend/`, compilar el JAR y ejecutar las pruebas HTTP que no requieren PostgreSQL.

```powershell
.\mvnw.cmd verify
```

Para ejecutar también las pruebas de persistencia, seguridad, catálogo, inventario, ventas y dashboard por HTTP real, preparar una base de pruebas vacía `ventas_inventarios_test` en PostgreSQL 17 desde una sesión administrativa de `psql`.

```sql
CREATE DATABASE ventas_inventarios_test OWNER ventas_app;
```

Desde `backend/`, con las credenciales locales del usuario de pruebas configuradas, ejecutar lo siguiente.

```powershell
.\mvnw.cmd '-Dpersistence.tests=true' verify
```

La suite usa `ventas_inventarios_test` en el puerto `5432` por defecto y puede usar otro puerto con `-Dpersistence.test.port`. Flyway prepara el esquema y Hibernate lo valida. Las pruebas de persistencia revierten sus transacciones y las pruebas HTTP eliminan sus propias filas de prueba.

Desde `frontend/`, instalar las dependencias del archivo de bloqueo y verificar el proyecto.

```powershell
npm.cmd ci
npm.cmd run typecheck
npm.cmd run lint
npm.cmd run build
```

## Ejecutar la pantalla temporal

Con PostgreSQL activo y `backend/.env` configurado, ejecutar el JAR de Spring Boot desde `backend/` después de compilarlo. Maven genera el ejecutable con el sufijo `-exec`.

```powershell
java -jar target/ventas-inventarios-0.1.0-exec.jar
```

En otra terminal, desde `frontend/`, iniciar Vite.

```powershell
npm.cmd run dev
```

Abrir [la pantalla temporal](http://127.0.0.1:5173/) y comprobar que muestre «Backend conectado». Vite dirige las solicitudes `/api` al backend, que escucha por defecto en `127.0.0.1:8080`. Las rutas públicas son la comprobación de estado, la obtención del token CSRF y el inicio de sesión con un token válido. Swagger UI y OpenAPI están deshabilitados por defecto.

## Configuración local de PostgreSQL

La aplicación está configurada para usar PostgreSQL en `localhost:5432`, con la base dedicada `ventas_inventarios` y el usuario exclusivo `ventas_app`. Para preparar una instalación nueva, abrir una sesión de `psql` con una cuenta administradora y ejecutar estas instrucciones en orden. `\password` solicitará una contraseña sin incluirla en la instrucción SQL.

```text
CREATE ROLE ventas_app LOGIN;
\password ventas_app
CREATE DATABASE ventas_inventarios OWNER ventas_app;
```

Usar `DB_URL`, `DB_USER` y `DB_PASSWORD` como variables de entorno o copiar `backend/.env.example` a `backend/.env` y completar el valor de `DB_PASSWORD` allí. Git excluye `.env`. Flyway es el único gestor del esquema y Hibernate está configurado con `ddl-auto=validate`. Las conexiones de PostgreSQL usan `America/Lima` y los instantes gestionados por JDBC se manejan en UTC.

## Crear el primer administrador

En `backend/.env`, agregar `BOOTSTRAP_ADMIN_ENABLED=true`, `BOOTSTRAP_ADMIN_USERNAME` y `BOOTSTRAP_ADMIN_PASSWORD`. Completar localmente la contraseña con al menos 12 caracteres y un máximo de 72 bytes en UTF-8. Al iniciar el backend, Flyway aplica las migraciones y el inicializador intenta crear la cuenta `ADMIN`. Si ya existe un `ADMIN`, incluso inactivo, o el nombre de usuario está ocupado, se conservan las cuentas existentes.

Después de comprobar el acceso, configurar `BOOTSTRAP_ADMIN_ENABLED=false`, retirar `BOOTSTRAP_ADMIN_PASSWORD` de `.env` y reiniciar el backend. Para un entorno HTTPS, configurar `SESSION_COOKIE_SECURE=true`. `SESSION_TIMEOUT` permite cambiar el tiempo de inactividad, que por defecto es `30m`.

## Flujo de sesión y CSRF para React

1. Solicitar `GET /api/auth/csrf` desde el mismo origen. Mantener las cookies del navegador con `credentials: 'same-origin'` y guardar en memoria los valores `headerName` y `token` de la respuesta.
2. Enviar `POST /api/auth/login` con el token en la cabecera indicada. El cuerpo es `application/x-www-form-urlencoded` con `username` y `password`, por ejemplo mediante `URLSearchParams`. Una respuesta válida devuelve la identidad y el rol en JSON y renueva el identificador de la sesión.
3. Tras iniciar sesión, volver a solicitar `GET /api/auth/csrf` y reemplazar el token guardado. Consultar `GET /api/auth/me` para recuperar la identidad. Adjuntar el token vigente en las operaciones que modifican datos.
4. Para salir, enviar `POST /api/auth/logout` con el token vigente. Después de recibir `200`, descartar el token y obtener uno nuevo con `GET /api/auth/csrf` antes de otro inicio de sesión. Ante `401`, solicitar al usuario que inicie sesión. Ante `403` con código `INVALID_CSRF`, obtener un token nuevo antes de volver a intentar la acción.

Solo `ADMIN` puede usar `GET /api/users`, `GET /api/users/{id}`, `POST /api/users`, `PUT /api/users/{id}` y `PATCH /api/users/{id}/status`. La lista admite `page` y `size`. El alta recibe `username`, `password` y `role`. La edición recibe `username` y `role`, y el cambio de estado recibe `active`.

## API de catálogo

`ADMIN` gestiona y consulta el catálogo completo. `VENDEDOR` puede consultar las categorías y los productos activos. El detalle de un recurso fuera de su alcance devuelve `404`. Los cambios requieren la sesión y un token CSRF vigente.

| Método | Ruta | Uso |
| --- | --- | --- |
| `GET` | `/api/categories`, `/api/products` | Listados con búsqueda, filtros, paginación y orden. |
| `GET` | `/api/categories/{id}`, `/api/products/{id}` | Detalle visible para el rol. |
| `POST` | `/api/categories`, `/api/products` | Alta con respuesta `201`, representación y cabecera `Location`. |
| `PUT` | `/api/categories/{id}`, `/api/products/{id}` | Edición con respuesta `200`. |
| `PATCH` | `/api/categories/{id}/status`, `/api/products/{id}/status` | Cambiar estado con `{"active": true}` o `{"active": false}` y respuesta `200`. |

- Los listados reciben `search` y `active` como parámetros opcionales. La búsqueda parcial ignora mayúsculas y minúsculas, y compara el nombre o también el SKU en productos. Usan `page` desde cero, `size` entre 1 y 100 con valor predeterminado 20, y `sort` con el formato `campo,asc` o `campo,desc`. El orden predeterminado es `id,asc`. El cuerpo contiene `items`, `page`, `size` y `totalElements`.
- Categorías admite ordenar por `id`, `name` y `active`. Para crear o editar, el cuerpo contiene `name`. La respuesta contiene `id`, `name` y `active`.
- Productos admite `categoryId` y `lowStock=true`. La alerta incluye productos activos de categorías activas con `stockQuantity <= minimumStock`. Admite ordenar por `id`, `name`, `sku`, `unitPrice`, `stockQuantity`, `minimumStock` y `active`.
- El alta de producto recibe `sku`, `name`, `categoryId`, `unitPrice` y `minimumStock`. La edición recibe `name`, `categoryId`, `unitPrice` y `minimumStock`. El SKU permanece fijo tras el alta. La respuesta incluye `id`, `sku`, `name`, `category`, `unitPrice` como cadena decimal de dos posiciones, `stockQuantity`, `minimumStock`, `active` y `lowStock`.
- Una escritura con campos no admitidos, como `stockQuantity`, devuelve `400`. Una categoría inactiva bloquea el alta, activación o reasignación de un producto activo. La desactivación de una categoría con productos activos y los duplicados devuelven `409`. Cuando se agota la espera por un bloqueo, el backend revierte la operación y devuelve `503`.

## API de inventario

Las rutas de inventario requieren `ADMIN` y las escrituras requieren CSRF. `VENDEDOR` consulta existencias del catálogo activo y alertas mediante `/api/products` y `lowStock=true`.

| Método y ruta | Parámetros o cuerpo | Respuesta |
| --- | --- | --- |
| `GET /api/inventory/stock` | `search`, `categoryId`, `active`, `lowStock`, `page`, `size` y `sort`, con el mismo contrato de productos. | `200` con existencias paginadas. |
| `GET /api/inventory/movements` | `productId`, `type` (`ENTRY`, `ADJUSTMENT`, `SALE`), `userId`, `from`, `to`, `page`, `size` y `sort`. | `200` con historial paginado. |
| `GET /api/inventory/movements/{id}` | Identificador del movimiento. | `200` con el detalle. |
| `POST /api/inventory/entries` | `productId`, `quantity` y `reason`. | `201` con movimiento `ENTRY` y cabecera `Location`. |
| `POST /api/inventory/adjustments` | `productId`, `quantity`, `direction` (`INCREASE` o `DECREASE`) y `reason`. | `201` con movimiento `ADJUSTMENT` y cabecera `Location`. |

- El historial usa fechas `YYYY-MM-DD` inclusivas en `America/Lima`, mientras `occurredAt` se devuelve como instante ISO-8601. La paginación empieza en cero, con 20 filas por defecto y un máximo de 100. Se puede ordenar por `occurredAt`, `id`, `type` o `quantityDelta`. El orden predeterminado es `occurredAt,desc`, con `id` como desempate. Cada movimiento devuelve `id`, `productId`, `sku`, `productName`, `userId`, `username`, `type`, `quantityDelta`, `occurredAt`, `reason` y `saleItemId`.
- La cantidad es un entero positivo de hasta `2147483647` y el motivo admite hasta 250 caracteres. El backend asigna autor, fecha y tipo. Los movimientos se conservan como historial y `SALE` se registra desde el servicio de ventas.
- Una entrada exige producto y categoría activos. Un ajuste con motivo permite corregir existencias incluso cuando el producto o la categoría están inactivos. El ajuste conserva sus estados y la disponibilidad comercial sigue sujeta a la activación del catálogo.
- Un saldo negativo, un desborde o una entrada a un producto o categoría inactivo devuelve `409`. Los campos inválidos devuelven `400`, los recursos inexistentes `404` y el agotamiento de la espera por bloqueo `503`. El stock y su movimiento se confirman juntos. `INVENTORY_LOCK_TIMEOUT_MS` fija la espera, con 5000 ms por defecto.

## Registro de ventas

`POST /api/sales` requiere una sesión `ADMIN` o `VENDEDOR` y la cabecera CSRF. El cuerpo acepta `items` con uno o más pares `productId` y `quantity`. Cada producto aparece una vez y su cantidad es un entero entre 1 y 2147483647. El servidor asigna la fecha, identifica al vendedor por su sesión y calcula los importes en PEN con los precios vigentes al adquirir los bloqueos.

```json
{
  "items": [{"productId": 7, "quantity": 2}]
}
```

Respuesta `201` tras confirmar la transacción. Los importes son cadenas decimales de dos posiciones y las líneas se devuelven por ID ascendente de producto.

```json
{
  "id": 42,
  "soldAt": "2026-12-06T15:30:00Z",
  "seller": {"id": 3, "username": "vendedor"},
  "items": [{"id": 65, "productId": 7, "sku": "P-007", "productName": "Cuaderno", "quantity": 2, "unitPrice": "4.50", "subtotal": "9.00"}],
  "totalAmount": "9.00"
}
```

- `400` para campos desconocidos, cantidades inválidas o productos repetidos. `401` para una sesión ausente en una solicitud con CSRF válido y `403` para permisos o CSRF inválidos.
- `404` para un producto inexistente. `409` para un producto o categoría inactivo, stock insuficiente o importes que excedan `NUMERIC(19,2)`. `503` cuando se agota la espera de un bloqueo.
- El servicio bloquea los productos por ID ascendente y confirma encabezado, detalles, saldo y una salida `SALE` por línea dentro de una sola transacción. `INVENTORY_LOCK_TIMEOUT_MS` se comparte con inventario y fija la espera por bloqueo, con 5000 ms por defecto.

## Historial de ventas y dashboard

Los cinco endpoints requieren una sesión `ADMIN` o `VENDEDOR`. `ADMIN` consulta todas las ventas. `VENDEDOR` consulta sus propias ventas, también en indicadores y ventas recientes. Los indicadores de catálogo son comunes a ambos roles. Los importes son cadenas decimales en PEN.

| Endpoint | Contrato |
| --- | --- |
| `GET /api/sales` | Filtros opcionales `id` para el identificador exacto, `sellerId` solo para `ADMIN`, y `from` y `to` como fechas inclusivas `YYYY-MM-DD` en `America/Lima`. Admite `page` desde cero, `size` de 1 a 100 y `sort` por `id`, `soldAt` o `totalAmount` con `asc` o `desc`. Por defecto usa 20 filas y `soldAt,desc`. El ID desempata el orden. |
| `GET /api/sales/{id}` | Devuelve el mismo detalle que la confirmación, con cantidades, precios unitarios históricos, subtotales y total. El acceso a una venta ajena o inexistente devuelve `404`. |
| `GET /api/dashboard/summary` | Importe y número de ventas del día en Lima, cantidad de productos activos en categorías activas y cantidad de esos productos con stock menor o igual a su mínimo. |
| `GET /api/dashboard/sales-trend` | Array con los últimos siete días de Lima, incluido hoy, en orden cronológico y con `"0.00"` los días sin ventas. |
| `GET /api/dashboard/recent-sales` | Array con hasta cinco ventas del mismo formato que el listado, ordenadas por fecha y luego ID descendentes. |

Por ejemplo, `GET /api/sales?from=2026-12-01&to=2026-12-06&page=0&size=20&sort=soldAt,desc` puede devolver lo siguiente.

```json
{
  "items": [{"id": 42, "soldAt": "2026-12-06T15:30:00Z", "seller": {"id": 3, "username": "vendedor"}, "totalUnits": 2, "totalAmount": "9.00"}],
  "page": 0,
  "size": 20,
  "totalElements": 1
}
```

Ejemplo de `GET /api/dashboard/summary`.

```json
{"date": "2026-12-06", "totalAmount": "9.00", "saleCount": 1, "activeProducts": 5, "lowStockProducts": 2}
```

Cada elemento de la evolución tiene la forma `{"date":"2026-12-06","totalAmount":"9.00"}`. `GET /api/dashboard/recent-sales` devuelve directamente un array de las filas de `items` del ejemplo de historial. Los filtros, tamaños u órdenes inválidos devuelven `400`. Si `VENDEDOR` envía `sellerId`, el listado devuelve `403`.

**Estado.** Fase 2, paso 6. Backend con autenticación por sesión, gestión de usuarios, catálogo, inventario, registro transaccional, historial de ventas y dashboard. La pantalla temporal del frontend funciona como comprobación de conectividad.
