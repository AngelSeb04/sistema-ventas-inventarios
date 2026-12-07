# 04. Modelo de datos

El modelo propone seis tablas en PostgreSQL 17. Cada tabla tendrá una PK `id` de tipo `BIGINT` generada por identidad. Los campos son obligatorios salvo donde se indique. Las FK serán restrictivas ante eliminaciones, sin borrado en cascada de registros históricos.

Flyway gestiona las tablas, claves, restricciones e índices mediante migraciones versionadas. `V1__create_initial_schema.sql` crea las seis tablas y sus índices. Hibernate valida la correspondencia del esquema con las entidades mediante `spring.jpa.hibernate.ddl-auto=validate`. Flyway mantiene su propio historial técnico de migraciones, separado de las seis entidades de negocio. Las entidades representan los campos `TIMESTAMPTZ` con `Instant`.

## `users`

| Atributo | Tipo | Clave o restricción |
| --- | --- | --- |
| `id` | `BIGINT` | PK. |
| `username` | `VARCHAR(60)` | Único. Se guarda recortado y en minúsculas. Requiere contenido. |
| `password_hash` | `VARCHAR(255)` | Hash de la contraseña. |
| `role` | `VARCHAR(10)` | `CHECK` para `ADMIN` o `VENDEDOR`. Un rol por cuenta. |
| `active` | `BOOLEAN` | Valor inicial `true`. |
| `session_version` | `BIGINT` | Valor inicial `0`, no negativo. Se incrementa al modificar el nombre de usuario, el rol o el estado para revocar sesiones anteriores. |
| `created_at` | `TIMESTAMPTZ` | Instante de registro. |

Flyway incorpora `session_version` mediante `V2__add_user_session_version.sql`, que inicializa en `0` las cuentas existentes.

## `categories`

| Atributo | Tipo | Clave o restricción |
| --- | --- | --- |
| `id` | `BIGINT` | PK. |
| `name` | `VARCHAR(100)` | Se guarda recortado y requiere contenido. Índice único sobre `lower(name)`. |
| `active` | `BOOLEAN` | Valor inicial `true`. Desactivación lógica después de verificar que la categoría no tenga productos activos. |

Flyway incorpora el estado de categoría mediante `V3__add_category_status.sql`. Las categorías existentes quedan activas.

## `products`

| Atributo | Tipo | Clave o restricción |
| --- | --- | --- |
| `id` | `BIGINT` | PK. |
| `category_id` | `BIGINT` | FK a `categories.id`. |
| `sku` | `VARCHAR(40)` | Único. Se guarda recortado, en mayúsculas y permanece fijo desde su creación. |
| `name` | `VARCHAR(150)` | Requiere contenido. |
| `unit_price` | `NUMERIC(19,2)` | Importe vigente positivo y finito en PEN. |
| `stock_quantity` | `INTEGER` | Valor inicial `0` y `CHECK` de saldo mayor o igual a cero. |
| `minimum_stock` | `INTEGER` | Valor inicial `0` y `CHECK` de mínimo mayor o igual a cero. |
| `active` | `BOOLEAN` | Valor inicial `true`. |

El nombre, la categoría, el precio y el stock mínimo pueden editarse. Los cambios de stock se realizan mediante movimientos. La consulta de ventas históricas muestra los importes guardados en `sale_items` y usa el catálogo para mostrar el SKU y el nombre actual del producto.

## `sales`

| Atributo | Tipo | Clave o restricción |
| --- | --- | --- |
| `id` | `BIGINT` | PK y referencia de búsqueda en el historial. |
| `user_id` | `BIGINT` | FK a `users.id`. Usuario que confirmó la venta. |
| `sold_at` | `TIMESTAMPTZ` | Instante de la confirmación asignado por el backend. |
| `total_amount` | `NUMERIC(19,2)` | Importe positivo y finito en PEN. El servicio lo calcula como suma de `line_total`. |

## `sale_items`

| Atributo | Tipo | Clave o restricción |
| --- | --- | --- |
| `id` | `BIGINT` | PK. |
| `sale_id` | `BIGINT` | FK a `sales.id`. |
| `product_id` | `BIGINT` | FK a `products.id`. |
| `quantity` | `INTEGER` | `CHECK (quantity > 0)`. |
| `unit_price` | `NUMERIC(19,2)` | Precio unitario histórico positivo y finito en PEN. |
| `line_total` | `NUMERIC(19,2)` | Importe positivo y finito. `CHECK (line_total = quantity * unit_price)`. |

`UNIQUE (sale_id, product_id)` garantiza una línea por producto en cada venta. `UNIQUE (id, product_id)` aporta la clave compuesta que usa la FK de movimientos para exigir que la línea y el movimiento correspondan al mismo producto.

## `inventory_movements`

| Atributo | Tipo | Clave o restricción |
| --- | --- | --- |
| `id` | `BIGINT` | PK. |
| `product_id` | `BIGINT` | FK a `products.id`. |
| `user_id` | `BIGINT` | FK a `users.id`. Usuario responsable. |
| `sale_item_id` | `BIGINT` | Admite `NULL`. Único cuando tiene valor. Junto con `product_id`, forma una FK a `sale_items (id, product_id)`. |
| `type` | `VARCHAR(10)` | `CHECK` para `ENTRY`, `ADJUSTMENT` o `SALE`. |
| `quantity_delta` | `INTEGER` | Variación firmada. Distinta de cero y con magnitud máxima igual a la mayor cantidad positiva admisible. |
| `occurred_at` | `TIMESTAMPTZ` | Instante del movimiento. Una salida por venta usa el mismo instante que `sold_at`. |
| `reason` | `VARCHAR(250)` | Admite `NULL`. Obligatorio y con contenido para `ENTRY` y `ADJUSTMENT`. |

Un `CHECK` por tipo exigirá que `ENTRY` tenga variación positiva y que `SALE` tenga variación negativa y una línea asociada. `ADJUSTMENT` admitirá ambos signos. En entradas y ajustes, `sale_item_id` debe ser `NULL`. El servicio asegurará que el movimiento `SALE` use el negativo de `sale_items.quantity` y el mismo usuario de `sales.user_id`. La FK compuesta garantiza la coincidencia del producto y la restricción única limita a una salida por línea. La creación de esa salida es obligatoria en el caso de uso de confirmación.

Para los importes se comprobará positividad y valor finito en la base. El servicio validará escala y rango antes de guardar, incluida la suma de la venta. El formato de usuario y SKU se normalizará antes de persistir.

## Relaciones

```mermaid
erDiagram
    categories ||..o{ products : categoriza
    users ||..o{ sales : registra
    users ||..o{ inventory_movements : realiza
    sales ||..|{ sale_items : contiene
    products ||..o{ sale_items : integra
    products ||..o{ inventory_movements : tiene
    sale_items |o..|| inventory_movements : origina

    users {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar role
        boolean active
        bigint session_version
        timestamptz created_at
    }
    categories {
        bigint id PK
        varchar name
        boolean active
    }
    products {
        bigint id PK
        bigint category_id FK
        varchar sku UK
        varchar name
        numeric unit_price
        integer stock_quantity
        integer minimum_stock
        boolean active
    }
    sales {
        bigint id PK
        bigint user_id FK
        timestamptz sold_at
        numeric total_amount
    }
    sale_items {
        bigint id PK
        bigint sale_id FK
        bigint product_id FK
        integer quantity
        numeric unit_price
        numeric line_total
    }
    inventory_movements {
        bigint id PK
        bigint product_id FK
        bigint user_id FK
        bigint sale_item_id FK, UK
        varchar type
        integer quantity_delta
        timestamptz occurred_at
        varchar reason
    }
```

La cardinalidad describe ventas confirmadas. Cada venta contiene una o más líneas. Cada línea tiene una salida asociada y un movimiento del inventario puede referir a una línea o quedar sin referencia cuando proviene de una entrada o un ajuste.

## Índices iniciales

Las PK y las restricciones únicas proporcionan índices para los identificadores, SKU, nombre de usuario, nombre de categoría normalizado y claves de línea de venta. El índice de `UNIQUE (sale_id, product_id)` también permite recuperar las líneas de una venta.

| Tabla | Índice | Uso |
| --- | --- | --- |
| `products` | `(category_id)` | Filtrar catálogo por categoría. |
| `sales` | `(sold_at DESC, id DESC)` | Historial y ventas recientes globales por fecha. |
| `sales` | `(user_id, sold_at DESC, id DESC)` | Historial, ventas recientes e indicadores por vendedor. |
| `sale_items` | `(product_id)` | Consultar las líneas históricas de un producto y respaldar su FK. |
| `inventory_movements` | `(product_id, occurred_at DESC, id DESC)` | Consultar el historial por producto. |
| `inventory_movements` | `(occurred_at DESC, id DESC)` | Consultar el historial general por fecha. |
| `inventory_movements` | `(user_id)` | Respaldar la FK al usuario responsable. |

La búsqueda parcial por nombre, el filtro por tipo de movimiento y la comparación entre stock actual y mínimo se resolverán con consultas sobre el volumen previsto. La necesidad de más índices se evaluará con los planes de ejecución y datos sintéticos.

El historial y el dashboard reutilizan `ix_sales_sold_at` e `ix_sales_user_sold_at` para límites de fecha y orden cronológico, y la PK de `sales` para búsquedas por ID. El índice único de `sale_items (sale_id, product_id)` también sirve para el detalle y la suma de unidades de una página. Los indicadores de catálogo usan un recuento con filtro sobre las filas activas.

## Consistencia de existencias y movimientos

`products.stock_quantity` es el saldo operativo para las consultas y la validación de disponibilidad. El historial registra los cambios desde el saldo inicial cero. Para cada producto debe cumplirse `stock_quantity = COALESCE(SUM(quantity_delta), 0)`, sumando sus movimientos confirmados. Cada operación calcula el nuevo saldo bajo bloqueo y guarda el cambio y su movimiento dentro de la misma transacción. Las correcciones de negocio se registran con `ADJUSTMENT`, con motivo y autor.

Cada movimiento conserva sus identificadores de producto y usuario. El historial presenta el SKU y los nombres actuales de esas referencias junto con la cantidad, el tipo, la fecha y el motivo registrados en el movimiento.

La conciliación de saldos se puede verificar con una consulta de solo lectura que compare cada producto con la suma de sus movimientos en una misma instantánea. Una diferencia requiere investigar la operación que la originó. La comprobación del total de una venta, la existencia de sus líneas y la concordancia de importes, cantidades, autoría y movimientos entre tablas se incorpora al servicio transaccional y a las pruebas de integración. Los `CHECK` por fila protegen los valores locales.

## Evaluación de las seis entidades

Las seis tablas cubren el alcance inicial. Un valor en `users.role` representa los dos roles fijos y el dashboard puede derivar sus métricas de ventas y productos. La sesión HTTP se mantiene en el backend y el identificador de la venta sirve para consultar su historial. El inventario corresponde a un almacén y queda representado mediante el saldo por producto y sus movimientos.

[Requisitos y permisos](01_requisitos.md) · [Reglas de negocio](02_reglas_negocio.md) · [Arquitectura](03_arquitectura.md)
