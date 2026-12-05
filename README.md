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
| `backend/` | Aplicación Spring Boot en `com.angelseb.ventasinventarios`, Maven Wrapper, migración inicial de Flyway y pruebas HTTP y de persistencia. |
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

Para ejecutar también las pruebas de persistencia, preparar `ventas_inventarios_test` en PostgreSQL 17 desde una sesión administrativa de `psql`.

```sql
CREATE DATABASE ventas_inventarios_test OWNER ventas_app;
```

Desde `backend/`, con las credenciales locales del usuario de pruebas configuradas, ejecutar lo siguiente.

```powershell
.\mvnw.cmd '-Dpersistence.tests=true' verify
```

La suite usa `ventas_inventarios_test` en el puerto `5432` por defecto y puede usar otro puerto con `-Dpersistence.test.port`. Flyway prepara el esquema de pruebas, Hibernate lo valida y las filas de prueba se revierten al terminar cada caso.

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

Abrir [la pantalla temporal](http://127.0.0.1:5173/) y comprobar que muestre «Backend conectado». Vite dirige las solicitudes `/api` al backend, que escucha por defecto en `127.0.0.1:8080`. El único endpoint público del backend es `GET /api/health`. Swagger UI y OpenAPI permanecen deshabilitados durante esta fase.

## Configuración local de PostgreSQL

La aplicación está configurada para usar PostgreSQL en `localhost:5432`, con la base dedicada `ventas_inventarios` y el usuario exclusivo `ventas_app`. Para preparar una instalación nueva, abrir una sesión de `psql` con una cuenta administradora y ejecutar estas instrucciones en orden. `\password` solicitará una contraseña sin incluirla en la instrucción SQL.

```text
CREATE ROLE ventas_app LOGIN;
\password ventas_app
CREATE DATABASE ventas_inventarios OWNER ventas_app;
```

Usar `DB_URL`, `DB_USER` y `DB_PASSWORD` como variables de entorno o copiar `backend/.env.example` a `backend/.env` y completar el valor de `DB_PASSWORD` allí. Git excluye `.env`. Flyway es el único gestor del esquema y Hibernate está configurado con `ddl-auto=validate`. Las conexiones de PostgreSQL usan `America/Lima` y los instantes gestionados por JDBC se manejan en UTC.

**Estado.** Fase 2, paso 1. Migración inicial, entidades JPA y repositorios implementados. La autenticación definitiva y los servicios de negocio corresponden a pasos posteriores.
