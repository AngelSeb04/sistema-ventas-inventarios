# 03. Arquitectura del sistema

## Monolito modular por capas

La lógica de negocio se ejecutará en una sola aplicación Spring Boot. Cada módulo agrupará su lógica por responsabilidad y expondrá servicios a los demás módulos cuando corresponda. La venta y el inventario compartirán una transacción en la misma base PostgreSQL.

| Componente | Responsabilidad |
| --- | --- |
| Frontend | React con TypeScript presenta las pantallas, administra el carrito y muestra los resultados y errores. Vite prepara la aplicación y Tailwind CSS se usa para los estilos. |
| Backend | Spring Boot expone la API REST, autentica solicitudes, autoriza operaciones, aplica las reglas y controla las transacciones. |
| Base de datos | PostgreSQL 17 conserva los datos y aplica restricciones, relaciones y bloqueos. Se accede a ella desde el backend. |

## Responsabilidades de las capas

| Capa | Responsabilidad |
| --- | --- |
| `controller` | Recibir solicitudes HTTP, validar el formato de entrada y delegar el caso de uso. Traducir la respuesta a JSON y su código HTTP. |
| `service` | Aplicar permisos sobre los datos, validar reglas de negocio y coordinar repositorios y límites transaccionales. |
| `repository` | Ejecutar consultas y escrituras con Spring Data JPA, incluidas proyecciones, paginación y lecturas con bloqueo. |
| `entity` | Representar los datos persistentes y sus relaciones mediante JPA. |
| `dto` | Definir el contrato de entrada y salida por caso de uso. Los DTO de venta reciben únicamente identificadores de productos y cantidades. |

El servicio de ventas coordina la confirmación y reutiliza `StockLedger` para bloquear los productos, validar el saldo y registrar las salidas en la misma transacción. Las consultas de historial pertenecen a `sales`. El dashboard reutiliza el alcance de ventas y la consulta de resúmenes para las ventas recientes, y obtiene los indicadores comunes del catálogo.

## API REST y JSON

La API usará el prefijo `/api` y recursos como `/api/products`, `/api/categories`, `/api/sales` e `/api/inventory/movements`. `POST /api/sales` confirmará la venta y devolverá `201` con su identificador y total cuando se complete la transacción. Las consultas que devuelven listados admitirán filtros y paginación donde corresponda.

Los importes de respuesta son cadenas decimales con punto y dos dígitos decimales para conservar su valor en el frontend TypeScript. El alta y la edición de productos reciben el precio como número decimal JSON. El backend calcula con `BigDecimal` y controla el rango antes de persistir. Las fechas e instantes se transmiten en formato ISO 8601. El identificador del vendedor y el total de la venta se determinan en el servidor.

OpenAPI describe los DTO, los códigos de error y los requisitos de sesión y CSRF. Swagger UI y la especificación están deshabilitados por defecto. El perfil local `api-docs` los habilita y exige una sesión `ADMIN`. Las escrituras conservan la autorización del módulo y el token CSRF vigente. El contrato de integración documenta los filtros y los permisos efectivos por endpoint. [Integración de OpenAPI y Swagger UI con Spring Boot](https://springdoc.org/getting-started.html)

## Autenticación y autorización

- Spring Security autentica usuarios de PostgreSQL mediante BCrypt y mantiene el contexto en una sesión HTTP. La cookie es `HttpOnly`, usa `SameSite=Lax` y se configura como `Secure` en HTTPS. El identificador de sesión cambia al iniciar sesión y la inactividad expira a los 30 minutos por defecto.
- El token CSRF se guarda en la sesión. `GET /api/auth/csrf` devuelve el token enmascarado y el nombre de su cabecera. `POST /api/auth/login` recibe un formulario codificado y devuelve JSON. El inicio y el cierre de sesión invalidan el token anterior. React solicita uno nuevo tras el ingreso y vuelve a solicitarlo antes de una nueva escritura si se limpió la sesión. `GET /api/auth/me` devuelve la identidad y el rol de la sesión.
- El filtro de seguridad comprueba el estado activo y `session_version` en PostgreSQL cada vez que se presenta una sesión autenticada. Al modificar el nombre de usuario, el rol o el estado, se incrementa esa versión en la misma transacción. Las sesiones anteriores quedan revocadas desde el cambio y se invalidan al volver a usarse. React accederá a la API desde el mismo origen mediante el proxy de Vite en desarrollo.
- La API de cuentas exige `ADMIN`. Las operaciones de escritura verifican de nuevo el rol y la versión de sesión del actor dentro de la transacción. Un bloqueo asesor de PostgreSQL serializa esas operaciones y la inicialización del administrador, de modo que el recuento del último `ADMIN` activo no queda expuesto a cambios concurrentes. La espera para el bloqueo de cuentas usa `USER_LOCK_TIMEOUT_MS` (5000 ms por defecto). El historial, el detalle y los indicadores comerciales acotan las consultas por el usuario de sesión cuando el rol es `VENDEDOR`.
- La primera cuenta `ADMIN` se crea mediante un inicializador de activación explícita, después de aplicar las migraciones y validar el esquema. Recibe el usuario y la contraseña por variables de entorno. Conserva las cuentas existentes cuando ya existe un `ADMIN`, incluso desactivado, o el nombre está ocupado. Solo se guarda el hash BCrypt.

[Protección CSRF para aplicaciones de una sola página en Spring Security](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)

## Organización del frontend

| Ruta bajo `frontend/src/` | Responsabilidad |
| --- | --- |
| `app/` | Configuración de React Router y definición de módulos, rutas y roles. |
| `api/` | Cliente `fetch` tipado, caché CSRF en memoria y errores de API. |
| `features/auth/` | Estado de sesión con Context, hook `useAuth`, tipos, servicio y formulario de acceso. |
| `layouts/` | Layout de login y estructura autenticada con navegación adaptable. |
| `components/` | Marca, botones, campos, indicadores y mensajes reutilizables. |
| `pages/` | Mensajes para rutas restringidas o inexistentes. |
| `features/` | Pantallas de dashboard, catálogo, inventario, ventas, historial y usuarios. |

El cliente consulta `/api/auth/me` al cargar, navegar o volver a enfocar la ventana. Así puede detectar una sesión expirada al retomar la actividad sin mantenerla viva mediante sondeos. El menú y las rutas comparten la misma matriz. El backend autoriza las operaciones, incluso cuando se solicitan fuera de la interfaz. Las escrituras requieren una acción explícita del usuario para repetirse.

## Transacciones y concurrencia

La confirmación se ejecuta en un método transaccional del servicio de ventas con aislamiento `READ COMMITTED`. La lectura usa el mismo bloqueo pesimista de escritura de inventario (`PESSIMISTIC_WRITE`). Ventas adquiere todos los bloqueos de producto por ID ascendente antes de leer las categorías. El catálogo bloquea el producto antes de la categoría, y la desactivación de una categoría comprueba si tiene productos activos sin bloquear sus filas. Una categoría de un producto activo no puede desactivarse durante una venta confirmable.

1. Validar el formato del carrito e identificar los productos. Adquirir los bloqueos por `products.id` ascendente y usar el estado obtenido por la lectura bloqueante.
2. Bajo bloqueo, verificar productos activos, precio vigente y stock suficiente. Calcular los importes y validar su rango.
3. Guardar la venta, las líneas y sus movimientos de salida. Descontar las cantidades de los productos en la misma transacción.
4. Confirmar la transacción antes de responder. Propagar cualquier error que deba provocar la reversión y configurar el rollback para las excepciones que puedan escapar del servicio, incluidas las comprobadas si se utilizan.

Las entradas y los ajustes seguirán el mismo protocolo por producto. Los cambios de precio o de estado activo también se harán bajo el bloqueo de la fila correspondiente. Si dos operaciones compiten por un producto, la segunda espera y valida con el estado disponible tras finalizar la primera. Las operaciones sobre productos distintos pueden avanzar en paralelo. El orden por identificador reduce el riesgo de interbloqueos y el `CHECK` de stock protege el saldo persistido. Los bloqueos se mantendrán solo durante el trabajo de base de datos y las validaciones del caso de uso.

Las escrituras del catálogo aplican `READ COMMITTED`. Editar o activar un producto bloquea su fila y luego la categoría correspondiente mediante `PESSIMISTIC_WRITE`. El alta de producto bloquea la categoría antes de comprobar su estado. La desactivación bloquea la categoría antes de consultar si existen productos activos. Hibernate actualiza los campos modificados del producto y preserva `stock_quantity`. El tiempo de espera se configura mediante `CATALOG_LOCK_TIMEOUT_MS`, con valor predeterminado de 5000 ms.

En los listados de productos, el repositorio carga la categoría en la consulta paginada mediante `EntityGraph`. El servicio aplica los permisos de visibilidad antes de paginar y utiliza un identificador como desempate al ordenar.

El inventario reutiliza las consultas de existencias del catálogo y el bloqueo pesimista por producto. Las escrituras abren una transacción `READ COMMITTED`, aplican un `lock_timeout` local y leen el saldo bajo bloqueo. El cálculo usa `long` antes de validar el rango de la columna `INTEGER`. `StockLedger` exige una transacción existente para que el saldo y el movimiento se confirmen o reviertan juntos, incluso cuando el futuro servicio de ventas coordine la operación. Cuando se tocan varios productos, el llamador debe bloquearlos por ID ascendente antes de consultar categorías o aplicar movimientos. El flujo de inventario bloquea una sola fila de producto y consulta la categoría sin adquirir otro bloqueo. El flujo de catálogo conserva el orden de producto y luego categoría.

Los movimientos se cargan con su producto y usuario en la consulta paginada. Las fechas del historial delimitan días en `America/Lima`. Para el fin inclusivo se usa un límite exclusivo al inicio del día siguiente.

El historial pagina los encabezados con su vendedor y agrega las unidades de la página en una segunda consulta agrupada. El detalle carga las líneas con sus productos en una sola consulta adicional. El dashboard agrega importes y recuentos desde `sales`, usando límites por instante antes de agrupar por día de Lima. La API completa únicamente los siete días de la serie con ceros donde corresponde. Los recuentos de catálogo se obtienen con un único agregado filtrado.

Una falta de stock o un importe fuera de rango devuelve un conflicto de negocio. El backend configura `lock_timeout` para la transacción actual, con un valor inicial configurable de 5 segundos por intento de adquirir un bloqueo. Si se supera la espera o PostgreSQL aborta por un interbloqueo, se revierte toda la operación y se devuelve `503`.

[Bloqueos de fila e interbloqueos en PostgreSQL 17](https://www.postgresql.org/docs/17/explicit-locking.html) · [Aislamiento `READ COMMITTED` en PostgreSQL 17](https://www.postgresql.org/docs/17/transaction-iso.html#XACT-READ-COMMITTED)

## Migraciones del esquema

Flyway aplicará las migraciones SQL versionadas de `backend/src/main/resources/db/migration` antes de que Hibernate compruebe el esquema. Hibernate se configurará con `spring.jpa.hibernate.ddl-auto=validate`. Todo cambio posterior se incorporará mediante una nueva migración. [Inicialización de base de datos en Spring Boot](https://docs.spring.io/spring-boot/how-to/data-initialization.html)

## Validaciones y errores

Los controladores validarán los campos requeridos, tipos, rangos y formatos. Los servicios comprobarán el estado del catálogo, las existencias, los precios y los permisos sobre recursos. Las restricciones de la base reforzarán las condiciones que se pueden comprobar al persistir.

La API devolverá un cuerpo JSON con `code`, `message` y, cuando corresponda, `fieldErrors`. Un manejador central atenderá los errores de aplicación y los manejadores de Spring Security usarán la misma forma. Las respuestas al usuario omitirán trazas, consultas y detalles internos.

| HTTP | Uso previsto |
| --- | --- |
| `400` | Solicitud inválida, líneas duplicadas, cantidad fuera de rango o formato monetario incorrecto. |
| `401` | Solicitud protegida sin sesión válida o autenticación fallida. |
| `403` | Operación prohibida para el rol o token CSRF inválido o ausente. |
| `404` | Recurso inexistente o recurso de venta fuera del alcance del vendedor. |
| `409` | Stock insuficiente, precio cambiado, producto inactivo o clave de negocio duplicada. |
| `500` | Error inesperado del servidor. |
| `503` | Operación abortada por interbloqueo o por superar el tiempo de espera del bloqueo. |

## Organización propuesta

| Área | Paquetes y componentes previstos |
| --- | --- |
| Backend | `com.angelseb.ventasinventarios.catalog` para productos y categorías, `sales` para ventas e historial, `inventory` para existencias y movimientos, `dashboard` para indicadores, `users` para cuentas y `security` para autenticación y autorización. Los nombres abreviados se ubicarán bajo el mismo paquete base. |
| Capas de backend | Subpaquetes `controller`, `service`, `repository`, `entity` y `dto` dentro de cada módulo donde se necesiten. `common.error` alojará el formato y manejo de errores compartidos. |
| Frontend | `src/features/dashboard`, `catalog`, `inventory`, `sales`, `users` y `auth`. `src/api` contiene el cliente HTTP y `src/components` los componentes reutilizables. |

## Pruebas e integración continua

Las pruebas de integración se ejecutarán contra PostgreSQL 17 real con el esquema aplicado por Flyway. Verificarán la consulta de bloqueo generada por JPA, el rollback, el agotamiento del tiempo de espera y el resultado ante dos ventas simultáneas. Durante la fase final, GitHub Actions automatizará la compilación de backend y frontend y la ejecución de las pruebas, incluidas las de integración con PostgreSQL real.

[Requisitos y permisos](01_requisitos.md) · [Reglas de negocio](02_reglas_negocio.md) · [Modelo de datos](04_modelo_datos.md)
