# 05. Contrato de integración con el frontend

React usa rutas relativas `/api` y JSON, con la excepción del formulario de inicio de sesión. En desarrollo, Vite reenvía ese prefijo a `BACKEND_URL` o, por defecto, a `http://127.0.0.1:8080`. Abre el frontend en [127.0.0.1:5173](http://127.0.0.1:5173/) y realiza las solicitudes desde ese origen. El navegador administra la cookie de sesión `JSESSIONID` con `HttpOnly` y `SameSite=Lax`. En HTTPS se habilita `Secure` mediante `SESSION_COOKIE_SECURE=true`.

## Matriz definitiva de permisos

| Operación | Anónimo | ADMIN | VENDEDOR |
| --- | --- | --- | --- |
| Salud, token CSRF e inicio de sesión | Sí | Sí | Sí |
| Identidad de sesión y cierre de sesión | — | Sí | Sí |
| Listados y detalles de categorías y productos | — | Todo el catálogo | Productos y categorías activos |
| Alta, edición y cambio de estado en usuarios, categorías y productos | — | Sí | — |
| Consulta de usuarios | — | Sí | — |
| Existencias y movimientos en `/api/inventory` | — | Sí | — |
| Entradas y ajustes | — | Sí | — |
| Confirmar venta | — | Sí | Sí |
| Historial y detalle de ventas | — | Todas | Solo ventas propias |
| Indicadores comerciales, evolución y ventas recientes | — | Todas las ventas | Solo ventas propias |
| Totales de catálogo del dashboard | — | Comunes | Comunes |
| Interfaz y especificación OpenAPI con perfil de desarrollo | — | Sí | — |

## Swagger en desarrollo

Desde `backend/`, inicia el JAR con el perfil `api-docs`.

```powershell
java -jar target/ventas-inventarios-0.1.0-exec.jar --spring.profiles.active=api-docs
```

Abre `/docs-login` en el mismo host y puerto del backend e inicia sesión como `ADMIN`. La interfaz está en `/swagger-ui/index.html` y la especificación en `/v3/api-docs` o `/v3/api-docs.yaml`.

Para probar una escritura, solicita `GET /api/auth/csrf` y copia `token` a `csrfHeader` mediante **Authorize**. Deja vacío `sessionCookie` porque el navegador envía la cookie de sesión. Obtén un token nuevo si cambia o expira la sesión.

## Convenciones y respuestas

- `GET /api/health` devuelve `200` y `{"status":"UP"}`. Los listados paginados devuelven `{items, page, size, totalElements}`. La numeración empieza en cero, con 20 filas por defecto y 100 como máximo. Un filtro de fecha acepta el día civil en Lima `YYYY-MM-DD`. Los instantes del backend se devuelven en ISO 8601, por ejemplo `2026-12-06T15:30:00Z`.
- Los identificadores son enteros positivos de 64 bits en JSON y las cantidades del carrito son enteros positivos de 32 bits. Los precios e importes de respuesta son cadenas decimales de dos posiciones en PEN. El alta o edición de producto recibe un decimal JSON positivo con hasta dos posiciones. El total que se muestra al confirmar la venta debe venir del servidor.
- `200` indica lectura, actualización o autenticación completada. `201` indica alta o confirmación. Categorías, productos, usuarios y movimientos incluyen `Location` en su alta.
- El error se representa con `code` y `message`. Cuando aplica, `fieldErrors` relaciona cada campo con su mensaje. Los clientes pueden usar `code` para distinguir casos de un mismo estado HTTP.

| HTTP | Manejo en el cliente |
| --- | --- |
| `400` | Mostrar el error de formato, filtros o campos y conservar la entrada editable. |
| `401` | Si proviene de login, mostrar el mensaje genérico de credenciales. En rutas de sesión, limpiar el estado de autenticación y pedir acceso. |
| `403` | `FORBIDDEN` indica permisos insuficientes. Ante `INVALID_CSRF`, verificar la sesión y obtener un token vigente antes de permitir otra acción. |
| `404` | Mostrar que el recurso está ausente o fuera del alcance de la cuenta. |
| `409` | Mostrar el conflicto concreto comunicado por el backend, como stock insuficiente o estado incompatible. |
| `503` | `RESOURCE_BUSY` indica reversión por bloqueo. Mostrar el mensaje y permitir que el usuario decida cuándo intentar de nuevo. |
| `500` | Mostrar el error genérico y conservar los datos necesarios para que el usuario revise el resultado. |

Ante una desconexión, un timeout del cliente u otra respuesta incierta de `POST /api/sales`, React conserva un bloqueo por cuenta en el navegador para evitar el reintento automático. El servidor pudo confirmar la transacción antes de que el navegador recibiera la respuesta. El historial completo permite revisar las operaciones. Visitarlo conserva el bloqueo y la confirmación explícita de la revisión permite empezar otra venta. Esta protección del cliente es independiente del contrato de `POST /api/sales`.

## Flujo de sesión y CSRF para React

1. Solicitar `GET /api/auth/csrf` desde el mismo origen. Mantener las cookies del navegador con `credentials: 'same-origin'` y guardar en memoria los valores `headerName` y `token` de la respuesta.
2. Enviar `POST /api/auth/login` con el token en la cabecera indicada. El cuerpo es `application/x-www-form-urlencoded` con `username` y `password`, por ejemplo mediante `URLSearchParams`. Una respuesta válida devuelve la identidad y el rol en JSON y renueva el identificador de la sesión.
3. Tras iniciar sesión, volver a solicitar `GET /api/auth/csrf` y reemplazar el token guardado. Consultar `GET /api/auth/me` para recuperar la identidad. Adjuntar el token vigente en las operaciones que modifican datos.
4. Para salir, enviar `POST /api/auth/logout` con el token vigente. Después de recibir `200`, descartar el token y obtener uno nuevo con `GET /api/auth/csrf` antes de otro inicio de sesión. Ante `401`, solicitar al usuario que inicie sesión. Ante `403` con código `INVALID_CSRF`, consultar primero `GET /api/auth/me`. Si responde `401`, volver al inicio de sesión. Si la cuenta sigue autenticada, renovar el token y dejar que el usuario repita la acción.

La sesión vence por inactividad en 30 minutos por defecto. `SESSION_TIMEOUT` permite cambiar ese plazo. El inicio de sesión y `GET /api/auth/me` devuelven `{"id":3,"username":"vendedor","role":"VENDEDOR"}`. La respuesta de CSRF tiene `headerName` y `token`. El cierre exitoso devuelve `{"status":"LOGGED_OUT"}`.

Solo `ADMIN` puede usar `GET /api/users`, `GET /api/users/{id}`, `POST /api/users`, `PUT /api/users/{id}` y `PATCH /api/users/{id}/status`. La lista admite `page` y `size`. El alta recibe `username`, `password` y `role`. La edición recibe `username` y `role`, y el cambio de estado recibe `active`. Las respuestas de usuario contienen `id`, `username`, `role`, `active` y `createdAt`. El listado usa orden ascendente por ID. Los roles válidos son `ADMIN` y `VENDEDOR`. El plazo para escrituras de cuentas se configura con `USER_LOCK_TIMEOUT_MS` (5000 ms por defecto).

La contraseña de alta requiere al menos 12 caracteres y un máximo de 72 bytes UTF-8. React verifica la coincidencia de la contraseña con su confirmación antes de enviar el formulario. El backend devuelve `409 LAST_ACTIVE_ADMIN` si el cambio dejaría el sistema sin un administrador activo.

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
