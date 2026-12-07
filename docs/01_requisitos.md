# 01. Requisitos del sistema

## Problema y objetivo

Cuando el catálogo, las ventas y las existencias se registran por separado, una operación puede quedar anotada sin el descuento de inventario correspondiente. También se vuelve difícil conocer el precio aplicado a una venta anterior o identificar quién realizó un ajuste.

El objetivo es centralizar estas operaciones y mantener un registro consistente de cada venta y de cada variación de stock, con permisos según el rol del usuario.

## Alcance

El proyecto representa un pequeño negocio simulado, con un almacén, datos sintéticos y moneda PEN. Comprende el flujo desde el mantenimiento del catálogo hasta la consulta de ventas confirmadas y movimientos de inventario. Quedan fuera del alcance las devoluciones, la facturación electrónica, la integración con SUNAT, las pasarelas de pago y la gestión de múltiples almacenes.

La prioridad es validar el registro de ventas, la consistencia del inventario, la concurrencia, la seguridad y las pruebas automatizadas. El dashboard se limita a las consultas e indicadores básicos de RF-01.

## Módulos y requisitos funcionales

| ID | Módulo | Requisito |
| --- | --- | --- |
| RF-01 | Dashboard | Mostrar importe total, número de ventas confirmadas, evolución diaria y ventas recientes según el alcance del usuario. Mostrar productos activos con stock menor o igual a su mínimo. |
| RF-02 | Productos | Registrar y editar productos con SKU fijo, nombre, categoría, precio y stock mínimo. Crear, consultar, renombrar y cambiar el estado de categorías. Buscar productos por SKU o nombre y filtrar por categoría, estado y stock bajo. Cambiar el estado de los productos conservando su historial. |
| RF-03 | Registro de ventas | Seleccionar varios productos activos, indicar cantidades y mostrar los importes antes de confirmar. El backend valida las existencias, calcula el total con los precios vigentes y confirma la operación completa. |
| RF-04 | Inventario | Consultar stock actual y alertas, registrar entradas y ajustes con motivo, y consultar el detalle e historial paginado por producto, tipo, usuario y fechas. |
| RF-05 | Historial de ventas | Buscar por identificador de venta, filtrar por fechas y consultar el detalle con los precios aplicados en la confirmación. |
| RF-06 | Usuarios y seguridad | Iniciar y cerrar sesión. El rol `ADMIN` puede consultar y crear cuentas, editar su nombre de usuario y rol, y activar o desactivar cuentas. Aplicar permisos en el backend y limitar el acceso a ventas según su autor. |

## Matriz de permisos

| Operación | `ADMIN` | `VENDEDOR` |
| --- | --- | --- |
| Iniciar y cerrar sesión | Sí, con cuenta activa | Sí, con cuenta activa |
| Consultar indicadores y ventas recientes del dashboard | Todas las ventas | Solo ventas propias |
| Consultar alertas de stock bajo | Sí | Sí |
| Consultar y buscar productos y sus existencias en el catálogo | Activos e inactivos | Solo productos activos de categorías activas |
| Consultar categorías del catálogo | Activas e inactivas | Solo activas |
| Crear, editar y cambiar el estado de productos | Sí | — |
| Crear, editar y cambiar el estado de categorías | Sí | — |
| Registrar ventas | Sí | Sí |
| Consultar existencias en el módulo de inventario | Activos e inactivos | — |
| Registrar entradas y ajustes | Sí | — |
| Consultar el historial de movimientos | Sí | — |
| Buscar ventas y consultar su detalle | Todas | Solo propias |
| Administrar cuentas | Sí | — |

Las ventas propias se identifican por el usuario que las registró. El mismo alcance se aplica al listado, a la consulta por identificador y a los agregados de ventas del dashboard. El vendedor consulta existencias y alertas desde el catálogo activo. Las rutas de inventario requieren el rol `ADMIN`. [Permisos por endpoint](05_integracion_api.md)

## Requisitos no funcionales

| ID | Requisito | Criterio de verificación |
| --- | --- | --- |
| RNF-01 | Integridad | Una venta fallida conserva los saldos y el historial previos. Dos ventas concurrentes sobre el mismo producto conservan un saldo igual o mayor a cero. |
| RNF-02 | Seguridad | Las contraseñas se almacenan como hashes. La API exige autenticación y valida el rol y el alcance de los datos para cada operación protegida. La sesión vence tras 30 minutos de inactividad, con un valor configurable. La primera cuenta `ADMIN` se crea mediante inicialización controlada con variables de entorno y se preservan las cuentas existentes. |
| RNF-03 | Trazabilidad | Cada movimiento conserva el producto, el instante y el usuario responsable. Las salidas por venta se vinculan a su línea de venta. |
| RNF-04 | Precisión | Los importes se manejan en PEN con dos decimales y se calculan con aritmética decimal en el backend. |
| RNF-05 | Usabilidad | Los formularios muestran errores por campo cuando corresponde. La confirmación de una venta informa su identificador y total. |
| RNF-06 | Mantenibilidad y pruebas | La lógica de negocio se organiza por módulos y capas. Las pruebas JUnit cubren reglas de negocio, transacciones y concurrencia con PostgreSQL. GitHub Actions automatiza la compilación y las verificaciones de backend y frontend. |
| RNF-07 | Consultas | Los listados de productos, ventas y movimientos se paginan. Los filtros se aplican en el backend antes de paginar. |
| RNF-08 | Evolución del esquema | Flyway aplica las migraciones versionadas. Hibernate valida la correspondencia del esquema con las entidades sin modificarlo. |
| RNF-09 | Documentación de la API | El contrato REST se documenta con OpenAPI. Las pruebas interactivas con Swagger UI respetan la autenticación, los permisos y la protección CSRF. |

[Reglas de negocio](02_reglas_negocio.md) · [Arquitectura](03_arquitectura.md) · [Modelo de datos](04_modelo_datos.md)
