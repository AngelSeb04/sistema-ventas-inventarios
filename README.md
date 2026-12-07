# Sistema Web de Gestión de Ventas e Inventarios

Proyecto de portafolio que centralizará las ventas, el catálogo de productos y el inventario de un pequeño negocio simulado. El objetivo es que cada venta confirmada descuente las existencias y deje un historial verificable de los importes y movimientos. Se utilizarán datos sintéticos y la moneda será el sol peruano (PEN).

## Alcance

El sistema incluirá un dashboard, gestión de productos y categorías, registro de ventas, control de inventario, historial de ventas y acceso para usuarios con roles `ADMIN` y `VENDEDOR`. El diseño contempla un solo almacén. Quedan fuera del alcance la facturación electrónica, la integración con SUNAT, las devoluciones y las pasarelas de pago.

Como proyecto de portafolio, la prioridad es demostrar la integridad de las ventas y del inventario, el control de concurrencia, la seguridad y las pruebas automatizadas. El dashboard complementará el flujo con indicadores básicos.

## Tecnologías

| Área | Tecnologías |
| --- | --- |
| Backend | Java 21.0.7, Maven 3.9.10 mediante Wrapper 3.3.4, Spring Boot y Spring Data JPA 4.2.0, Spring Security 7.2.0, Hibernate ORM 7.4.15.Final, Hibernate Validator 9.1.6.Final, Springdoc OpenAPI 3.2.1 y JUnit 6.1.3 |
| Frontend | Node.js 22.15.1, npm 10.9.2, React 19.3.1, TypeScript 5.9.3, Vite 8.4.1, Tailwind CSS 4.3.5, React Router 7.18.7, Lucide React 1.88.0 y ESLint 10.16.0 |
| Datos | PostgreSQL 17.5, controlador JDBC 42.7.14 y Flyway 12.11.0 con soporte para PostgreSQL |
| Desarrollo y control de versiones | Windows, Visual Studio Code, Git y GitHub |
| Integración continua | GitHub Actions para compilar y ejecutar pruebas |

El diseño propone un monolito modular por capas. El frontend se comunicará con el backend por una API REST con JSON. El backend concentrará las reglas de negocio, los permisos y las transacciones de PostgreSQL.

Docker, Testcontainers y el despliegue en la nube quedan como opciones para una evaluación posterior.

## Estructura del proyecto

| Ruta | Contenido previsto |
| --- | --- |
| `backend/` | Aplicación Spring Boot en `com.angelseb.ventasinventarios`, Maven Wrapper, migraciones Flyway, autenticación por sesión, API de usuarios y pruebas. |
| `frontend/` | Aplicación React con TypeScript. Incluye login, dashboard, catálogo, inventario, registro e historial de ventas y gestión de usuarios por rol. |
| `database/` | Recursos auxiliares de base de datos. Las migraciones de Flyway se integrarán en `backend/`. |
| `docs/` | Documentación de requisitos y diseño técnico. |

- [Requisitos y matriz de permisos](docs/01_requisitos.md)
- [Reglas de negocio](docs/02_reglas_negocio.md)
- [Arquitectura](docs/03_arquitectura.md)
- [Modelo de datos y diagrama entidad-relación](docs/04_modelo_datos.md)
- [Contrato de integración y matriz de permisos de la API](docs/05_integracion_api.md)
- [Generar y abrir la demo con datos sintéticos](docs/06_datos_demostracion.md)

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

La suite usa `ventas_inventarios_test` en el puerto `5432` por defecto y puede usar otro puerto con `-Dpersistence.test.port`. Flyway prepara el esquema y Hibernate lo valida. Las pruebas de persistencia revierten sus transacciones y las pruebas HTTP eliminan sus propias filas de prueba. El recorrido integral requiere que la base de pruebas comience sin una cuenta ADMIN previa para verificar la inicialización. Realiza el flujo completo por HTTP y coteja los saldos, los importes y la trazabilidad en PostgreSQL. Los escenarios existentes también cubren rollback, concurrencia, revocación de sesiones y permisos.

Desde `frontend/`, instalar las dependencias del archivo de bloqueo y verificar el proyecto.

```powershell
npm.cmd ci
npm.cmd run typecheck
npm.cmd run lint
npm.cmd run build
```

## Integración continua

El [workflow de CI](.github/workflows/ci.yml) está configurado para ejecutarse en cada push a `main`, en pull requests hacia `main` y manualmente desde **Actions**. Los trabajos de backend y frontend se ejecutan de forma independiente.

- **Backend.** Java 21 y Maven Wrapper con caché de dependencias. Ejecuta la suite completa, incluidas las pruebas de concurrencia, contra PostgreSQL 17. Cada ejecución usa una base vacía `ventas_inventarios_test` y credenciales sintéticas. Flyway aplica las migraciones y Hibernate valida el esquema.
- **Frontend.** Node.js 22 y caché de npm. Ejecuta `npm ci`, `npm run typecheck`, `npm run lint` y `npm run build`.

Ambos trabajos se limitan a validar el código y tienen acceso de solo lectura al repositorio.

## Abrir la aplicación local

Para evaluar los módulos con un catálogo, inventario y ventas de ejemplo, sigue la [guía de demostración](docs/06_datos_demostracion.md). La carga es explícita y usa una base PostgreSQL local dedicada.

Con PostgreSQL activo y `backend/.env` configurado, ejecutar el JAR de Spring Boot desde `backend/` después de compilarlo. Maven genera el ejecutable con el sufijo `-exec`.

```powershell
java -jar target/ventas-inventarios-0.1.0-exec.jar
```

En otra terminal, desde `frontend/`, iniciar Vite.

```powershell
npm.cmd run dev
```

Abre [la aplicación](http://127.0.0.1:5173/) e inicia sesión con una cuenta activa del backend. Si la instalación todavía no tiene una cuenta, sigue el procedimiento de creación del primer administrador. Vite dirige las solicitudes `/api` a `http://127.0.0.1:8080` por defecto. Si el backend escucha en otro puerto, define `BACKEND_URL` al iniciar Vite.

En el dashboard, `ADMIN` consulta las ventas generales y `VENDEDOR` sus propias ventas. Ambos roles ven los indicadores del catálogo activo. Los importes se muestran en PEN y las fechas corresponden a Lima. El gráfico permite abrir una tabla con los valores diarios exactos. El acceso de stock bajo dirige a `/productos?lowStock=true`.

En **Productos y categorías**, `ADMIN` puede registrar, editar y cambiar el estado de ambos recursos. `VENDEDOR` consulta el catálogo activo. Las pestañas conservan la búsqueda, los filtros, el orden y la página en la URL mientras se navega por el historial.

En **Inventario**, `ADMIN` consulta existencias, registra entradas y ajustes con motivo, y filtra el historial por producto, responsable, tipo y fecha de Lima. La confirmación muestra un saldo estimado. Tras guardar, se consulta el saldo actualizado en el servidor. Si se pierde la conexión al confirmar, revisa **Movimientos** antes de repetir la operación.

En **Nueva venta**, `ADMIN` y `VENDEDOR` seleccionan productos activos, revisan el carrito y confirman la venta. La pantalla muestra el importe definitivo y permite abrir su detalle en **Historial de ventas**. Si la respuesta se pierde, el registro permanece bloqueado para esa cuenta en el navegador. Consulta el historial completo y confirma explícitamente que lo revisaste antes de empezar otra venta. El bloqueo del navegador protege contra reintentos accidentales.

**Historial de ventas** permite buscar por identificador, filtrar por fechas de Lima y consultar precios históricos. `ADMIN` puede filtrar por vendedor. `VENDEDOR` consulta únicamente sus propias ventas.

En **Usuarios**, `ADMIN` registra cuentas, edita el nombre y el rol, y confirma cambios de estado. La API pagina las cuentas y la búsqueda y los filtros se aplican a la página visible. Cambiar el nombre, rol o estado invalida las sesiones de la cuenta afectada.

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

## Swagger y OpenAPI local

Después de compilar el JAR, inicia el backend desde `backend/` con el perfil de desarrollo explícito.

```powershell
java -jar target/ventas-inventarios-0.1.0-exec.jar --spring.profiles.active=api-docs
```

1. Abre [el acceso local a la documentación](http://127.0.0.1:8080/docs-login) e inicia sesión como `ADMIN`. Usa el mismo host y puerto para toda la sesión. La interfaz está en `/swagger-ui/index.html` y la especificación en `/v3/api-docs` o `/v3/api-docs.yaml`.
2. Para probar una escritura, ejecuta `GET /api/auth/csrf` en Swagger y copia `token` a `csrfHeader` mediante **Authorize**. El navegador envía por sí mismo la cookie HttpOnly desde ese origen. Deja vacío `sessionCookie`.
3. Tras cerrar sesión, iniciar otra o expirar la sesión, obtén un token vigente y actualiza `csrfHeader`. Swagger y OpenAPI están deshabilitados por defecto. Activa el perfil solo para el desarrollo local.

**Estado.** Fase 4 completa. Los seis módulos se verificaron con pruebas de navegación, permisos y flujos de trabajo en Chromium sin interfaz y PostgreSQL aislado. La primera ejecución del workflow en GitHub está pendiente.
