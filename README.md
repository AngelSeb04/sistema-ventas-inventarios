# Sistema Web de Gestión de Ventas e Inventarios

Proyecto de portafolio que centralizará las ventas, el catálogo de productos y el inventario de un pequeño negocio simulado. El objetivo es que cada venta confirmada descuente las existencias y deje un historial verificable de los importes y movimientos. Se utilizarán datos sintéticos y la moneda será el sol peruano (PEN).

## Alcance

El sistema incluirá un dashboard, gestión de productos y categorías, registro de ventas, control de inventario, historial de ventas y acceso para usuarios con roles `ADMIN` y `VENDEDOR`. El diseño contempla un solo almacén. Quedan fuera del alcance la facturación electrónica, la integración con SUNAT, las devoluciones y las pasarelas de pago.

Como proyecto de portafolio, la prioridad es demostrar la integridad de las ventas y del inventario, el control de concurrencia, la seguridad y las pruebas automatizadas. El dashboard complementará el flujo con indicadores básicos.

## Tecnologías

| Área | Tecnologías |
| --- | --- |
| Backend | Java 21, Maven, Spring Boot, Spring Security, Spring Data JPA, API REST con Swagger/OpenAPI y JUnit |
| Frontend | React con TypeScript, Vite y Tailwind CSS |
| Datos | PostgreSQL 17 y migraciones versionadas con Flyway |
| Desarrollo y control de versiones | Windows, Visual Studio Code, Git y GitHub |
| Integración continua | GitHub Actions para compilar y ejecutar pruebas en la fase final |

El diseño propone un monolito modular por capas. El frontend se comunicará con el backend por una API REST con JSON. El backend concentrará las reglas de negocio, los permisos y las transacciones de PostgreSQL.

Docker, Testcontainers y el despliegue en la nube quedan como opciones para una evaluación posterior.

## Estructura del proyecto

| Ruta | Contenido previsto |
| --- | --- |
| `backend/` | Aplicación Spring Boot y pruebas con JUnit. |
| `frontend/` | Aplicación React con TypeScript. |
| `database/` | Recursos auxiliares de base de datos. Las migraciones de Flyway se integrarán en `backend/`. |
| `docs/` | Documentación de requisitos y diseño técnico. |

- [Requisitos y matriz de permisos](docs/01_requisitos.md)
- [Reglas de negocio](docs/02_reglas_negocio.md)
- [Arquitectura](docs/03_arquitectura.md)
- [Modelo de datos y diagrama entidad-relación](docs/04_modelo_datos.md)

**Estado.** Fase 1, paso 2. Requisitos y diseño técnico documentados. La implementación y la creación de la base de datos quedan para una etapa posterior.
