# Sistema Web de Gestión de Ventas e Inventarios

[![Estado de integración continua](https://github.com/AngelSeb04/sistema-ventas-inventarios/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/AngelSeb04/sistema-ventas-inventarios/actions/workflows/ci.yml?query=branch%3Amain)

Proyecto personal de portafolio de Ingeniería de Sistemas. Simula la operación de una tienda de equipos tecnológicos y accesorios. Lo desarrollé para practicar cómo registrar ventas, mantener las existencias consistentes y consultar el historial de cada operación. Los datos comerciales son sintéticos y los importes se expresan en soles peruanos (PEN).

## Funcionalidades

- **Dashboard.** Indicadores del día, evolución semanal, ventas recientes y alertas de stock bajo.
- **Productos y categorías.** Búsqueda, filtros, precios, stock mínimo y activación o desactivación del catálogo.
- **Inventario.** Consulta de existencias, registro de entradas y ajustes, e historial de movimientos.
- **Nueva venta.** Selección de productos, revisión del carrito, validación de stock y confirmación.
- **Historial de ventas.** Filtros por fecha y consulta del detalle con los precios originales.
- **Usuarios.** El administrador gestiona cuentas, roles y estados de acceso. El vendedor consulta el catálogo activo, registra ventas y ve sus propios indicadores e historial.

Consulta el alcance y los permisos de cada rol en los [requisitos](docs/01_requisitos.md).

## Capturas

Las capturas se tomaron con la cuenta de demostración y una base temporal de datos sintéticos.

| Inicio de sesión | Dashboard |
| --- | --- |
| ![Formulario de inicio de sesión](docs/screenshots/01-login.jpg) | ![Indicadores, evolución semanal y ventas recientes](docs/screenshots/02-dashboard.png) |

| Productos y categorías | Inventario |
| --- | --- |
| ![Catálogo con precios, existencias y estados](docs/screenshots/03-productos.png) | ![Existencias y disponibilidad de productos](docs/screenshots/04-inventario.png) |

| Nueva venta | Historial de ventas |
| --- | --- |
| ![Catálogo y carrito con productos y total estimado](docs/screenshots/05-nueva-venta.png) | ![Ventas registradas y filtros por fecha](docs/screenshots/06-historial.png) |

## Tecnologías y arquitectura

| Área | Tecnologías |
| --- | --- |
| Backend | Java 21, Maven Wrapper, Spring Boot, Spring Security, Spring Data JPA, Hibernate, OpenAPI y JUnit |
| Frontend | React, TypeScript, Vite, Tailwind CSS y React Router |
| Datos y automatización | PostgreSQL 17, Flyway y GitHub Actions |

El backend es un monolito modular por capas. Los controladores reciben las solicitudes REST, los servicios aplican las reglas de negocio y los repositorios acceden a PostgreSQL. El frontend consume la API en JSON. Flyway gestiona el esquema y Hibernate valida su correspondencia con las entidades. [Arquitectura](docs/03_arquitectura.md) · [Contrato de la API y Swagger](docs/05_integracion_api.md)

- **Transacciones y concurrencia.** La confirmación guarda la venta, sus líneas, los movimientos y los nuevos saldos en una transacción. Los productos se bloquean con `PESSIMISTIC_WRITE` por ID ascendente y se valida el stock bajo aislamiento `READ COMMITTED`.
- **Seguridad.** Spring Security valida en el servidor los roles `ADMIN` y `VENDEDOR`. El acceso usa sesión HTTP, cookie `HttpOnly`, protección CSRF y contraseñas con BCrypt.
- **Trazabilidad.** Cada línea de venta conserva su precio unitario y tiene un movimiento de salida asociado. Los movimientos identifican el producto, la fecha y el usuario responsable.

Más detalles en las [reglas de negocio](docs/02_reglas_negocio.md) y el [modelo de datos](docs/04_modelo_datos.md).

| Ruta | Contenido |
| --- | --- |
| `backend/` | API Spring Boot, migraciones Flyway, cargador de la demo y pruebas |
| `frontend/` | Interfaz React y cliente de la API |
| `docs/` | Documentación técnica y capturas |
| `.github/workflows/` | Configuración de integración continua |

## Ejecutar en Windows

Necesitas JDK 21, Node.js 22.13 o posterior de la rama 22 con npm, y PostgreSQL 17. Ejecuta los comandos desde una terminal PowerShell.

1. Con PostgreSQL en ejecución, abre `psql` con una cuenta administradora y crea el rol y la base de desarrollo si todavía no existen. `\password` solicita la contraseña del rol.

   ```text
   CREATE ROLE ventas_app LOGIN;
   \password ventas_app
   CREATE DATABASE ventas_inventarios OWNER ventas_app;
   ```

2. Desde `backend/`, crea `.env` a partir del ejemplo si aún no tienes uno.

   ```powershell
   if (-not (Test-Path .env)) { Copy-Item .env.example .env }
   ```

   Completa `DB_PASSWORD` en `.env` y ajusta `DB_URL` o `DB_USER` si cambian los valores del ejemplo. Para crear el primer administrador, define `BOOTSTRAP_ADMIN_ENABLED=true`, `BOOTSTRAP_ADMIN_USERNAME` y `BOOTSTRAP_ADMIN_PASSWORD`. La contraseña debe tener al menos 12 caracteres y como máximo 72 bytes UTF-8. Git excluye `.env`.

   ```powershell
   .\mvnw.cmd verify
   java -jar target/ventas-inventarios-0.1.0-exec.jar
   ```

3. En otra terminal, desde `frontend/`, instala las dependencias e inicia Vite.

   ```powershell
   npm.cmd ci
   npm.cmd run dev
   ```

4. Abre la aplicación e inicia sesión con tu administrador. Vite dirige `/api` al backend local en el puerto `8080`. Si usas otro puerto, define `BACKEND_URL` antes de iniciar Vite. Tras confirmar el acceso inicial, desactiva el bootstrap, retira `BOOTSTRAP_ADMIN_PASSWORD` de `.env` y reinicia el backend. [Abrir la aplicación](http://127.0.0.1:5173/)

### Probar con datos sintéticos

La demo incluye **60 productos, 5 cuentas y 300 ventas** de los últimos 90 días. El cargador se activa mediante un comando explícito y exige una base local vacía `ventas_inventarios_demo`. Puedes iniciar sesión como `demo.admin` o `demo.vendedor1` con la contraseña sintética que elijas para cada rol. La guía incluye los comandos de PostgreSQL y PowerShell y la apertura de la demo en el puerto `5174`. [Guía de datos sintéticos](docs/06_datos_demostracion.md)

## Pruebas e integración continua

`mvnw.cmd verify` ejecuta las pruebas HTTP básicas sin PostgreSQL. Para ejecutar la suite completa, prepara una base vacía y separada `ventas_inventarios_test` en PostgreSQL 17.

```sql
CREATE DATABASE ventas_inventarios_test OWNER ventas_app;
```

Desde `backend/`, con las credenciales de ese rol configuradas, ejecuta:

```powershell
.\mvnw.cmd '-Dpersistence.tests=true' verify
```

Las pruebas usan el puerto `5432` por defecto. Puedes indicar otro con `-Dpersistence.test.port`. La suite de 49 pruebas cubre, entre otros casos, persistencia, concurrencia de ventas, reversión de transacciones y permisos.

Desde `frontend/`, ejecuta `npm.cmd ci`, `npm.cmd run typecheck`, `npm.cmd run lint` y `npm.cmd run build`.

El workflow ejecuta estas verificaciones en dos trabajos independientes con PostgreSQL 17 temporal para el backend. Se activa con push o pull requests hacia `main` y también de forma manual. Los trabajos de backend y frontend pasaron en la primera ejecución en GitHub. La insignia muestra el estado actual de `main`. [Workflow de CI](.github/workflows/ci.yml) · [Primera ejecución](https://github.com/AngelSeb04/sistema-ventas-inventarios/actions/runs/47887004935)
