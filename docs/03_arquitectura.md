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
| `dto` | Definir el contrato de entrada y salida por caso de uso. Los DTO de venta reciben identificadores, cantidades y precios esperados para validar la confirmación. |

El servicio de ventas coordinará la confirmación y usará los servicios de catálogo e inventario dentro de la misma transacción. Las consultas de historial pertenecerán a `sales`. El dashboard usará consultas de lectura de `sales` y `catalog` para los indicadores básicos, con el mismo alcance de permisos de los listados.

## API REST y JSON

La API usará el prefijo `/api` y recursos como `/api/products`, `/api/categories`, `/api/sales` e `/api/inventory/movements`. `POST /api/sales` confirmará la venta y devolverá `201` con su identificador y total cuando se complete la transacción. Las consultas que devuelven listados admitirán filtros y paginación donde corresponda.

Los importes viajarán como cadenas decimales con punto y dos dígitos decimales para conservar su valor en el frontend TypeScript. El backend calculará con `BigDecimal` y controlará el rango antes de persistir. Las fechas e instantes se transmitirán en formato ISO 8601. El identificador del vendedor y el total de la venta se determinarán en el servidor.

El contrato OpenAPI describirá los DTO, códigos de error y requisitos de sesión y CSRF. Swagger UI y la especificación estarán habilitados solo en el perfil de desarrollo y requerirán una sesión `ADMIN`. Para probar operaciones que modifican datos, Swagger UI enviará la cookie de sesión y la cabecera con el token obtenido de `/api/auth/csrf`. Cada llamada conservará los permisos definidos para la ruta. [Integración de OpenAPI y Swagger UI con Spring Boot](https://springdoc.org/getting-started.html)

## Autenticación y autorización

- Se propone autenticación por usuario y contraseña con sesión HTTP administrada por Spring Security. Los hashes se guardarán con BCrypt mediante `PasswordEncoder`. La sesión identificará al usuario por medio de una cookie `HttpOnly`, `SameSite=Lax` y `Secure` en HTTPS. El identificador de sesión se renovará al iniciar sesión. El plazo de expiración por inactividad será de 30 minutos por defecto y se podrá configurar.
- El frontend realizará solicitudes a la API desde el mismo origen. En desarrollo se prevé un proxy de Vite para `/api`. Spring Security exigirá un token CSRF en las operaciones que cambian estado, incluidos el inicio y el cierre de sesión. React podrá obtenerlo mediante `GET /api/auth/csrf`, enviarlo en la cabecera indicada por el backend y renovarlo después de iniciar o cerrar sesión.
- `POST /api/auth/login` iniciará la sesión, `GET /api/auth/me` devolverá la identidad y el rol, y `POST /api/auth/logout` invalidará la sesión. El inicio de sesión y la consulta del token CSRF tendrán acceso público. Las rutas de negocio requerirán autenticación.
- El backend verificará la cuenta activa en cada solicitud protegida y aplicará el rol a nivel de ruta o método. Los servicios limitarán las consultas del vendedor a sus propias ventas. Al desactivar una cuenta se invalidarán sus sesiones activas en la instancia del monolito. La interfaz mostrará acciones según el rol del usuario.
- La primera cuenta `ADMIN` se creará mediante un inicializador de activación explícita, después de aplicar las migraciones y validar el esquema. El usuario y la contraseña se recibirán mediante variables de entorno. Si ya existe una cuenta `ADMIN` o el nombre de usuario está ocupado, el inicializador conservará las cuentas existentes, incluidas las desactivadas. Se persistirá únicamente el hash BCrypt y las credenciales quedarán fuera del repositorio y los registros de la aplicación.

[Protección CSRF para aplicaciones de una sola página en Spring Security](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)

## Transacciones y concurrencia

La confirmación se ejecutará en un método transaccional del servicio de ventas con aislamiento `READ COMMITTED`. La lectura de los productos usará un bloqueo pesimista de escritura en Spring Data JPA (`PESSIMISTIC_WRITE`). Su equivalente de diseño en PostgreSQL es una lectura de filas con `SELECT ... FOR UPDATE`, sujeta a verificación en la etapa de implementación.

1. Validar el formato del carrito e identificar los productos. Adquirir los bloqueos por `products.id` ascendente y usar el estado obtenido por la lectura bloqueante.
2. Bajo bloqueo, verificar productos activos, precio vigente y stock suficiente. Calcular los importes y validar su rango.
3. Guardar la venta, las líneas y sus movimientos de salida. Descontar las cantidades de los productos en la misma transacción.
4. Confirmar la transacción antes de responder. Propagar cualquier error que deba provocar la reversión y configurar el rollback para las excepciones que puedan escapar del servicio, incluidas las comprobadas si se utilizan.

Las entradas y los ajustes seguirán el mismo protocolo por producto. Los cambios de precio o de estado activo también se harán bajo el bloqueo de la fila correspondiente. Si dos operaciones compiten por un producto, la segunda espera y valida con el estado disponible tras finalizar la primera. Las operaciones sobre productos distintos pueden avanzar en paralelo. El orden por identificador reduce el riesgo de interbloqueos y el `CHECK` de stock protege el saldo persistido. Los bloqueos se mantendrán solo durante el trabajo de base de datos y las validaciones del caso de uso.

Este enfoque permite validar el carrito completo de forma uniforme para el volumen previsto de un pequeño negocio. Una colisión de stock o precio devuelve un conflicto de negocio. Antes de adquirir los bloqueos, el backend configurará `lock_timeout` para la transacción actual, con un valor inicial configurable de 5 segundos por intento de adquirir un bloqueo. Si se supera la espera o PostgreSQL aborta por un interbloqueo, se revertirá toda la operación y se devolverá `503`. El mensaje por espera agotada indicará que la operación no se completó y que se puede volver a intentar.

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
| Frontend | `src/features/dashboard`, `products`, `sales`, `inventory`, `sales-history` y `auth`. `src/api` contendrá el cliente HTTP y `src/components` los componentes reutilizables. |

## Pruebas e integración continua

Las pruebas de integración se ejecutarán contra PostgreSQL 17 real con el esquema aplicado por Flyway. Verificarán la consulta de bloqueo generada por JPA, el rollback, el agotamiento del tiempo de espera y el resultado ante dos ventas simultáneas. Durante la fase final, GitHub Actions automatizará la compilación de backend y frontend y la ejecución de las pruebas, incluidas las de integración con PostgreSQL real.

[Requisitos y permisos](01_requisitos.md) · [Reglas de negocio](02_reglas_negocio.md) · [Modelo de datos](04_modelo_datos.md)
