# BarberHub API (Spring Boot 3.5 · Java 21)

Arquitectura en capas: `web` (controladores) → `servicio` (reglas y permisos) → `repositorio` (JdbcClient; las reservas usan los procedimientos almacenados) → MariaDB. Seguridad stateless con JWT HS256 (`config/SecurityConfig` tiene la tabla de permisos por rol). Errores centralizados en `error/ManejadorErrores` con el formato del contrato.

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev     # desarrollo (usuario barberhub_app)
mvn package -DskipTests && java -jar target/barberhub-api.jar
```
Producción: variables `BH_DB_URL`, `BH_DB_USER`, `BH_DB_PASSWORD`, `BH_JWT_SECRET` (≥ 32 caracteres). `BH_RELOJ_FIJO=2026-11-12T15:10` fija la hora (demos).

**Pruebas** (necesitan MariaDB local y el cliente `mariadb`; crean `barberhub_test` desde `database/barberhub.sql`):
```bash
BH_TEST_DB_USER=root BH_TEST_DB_PASSWORD=xxx mvn test
```
- `ContratoOpenApiTest`: recorre las 41 operaciones y valida cada petición y respuesta contra `api/barberhub_openapi.yaml`.
- `ReservasMultiBarberoTest`: casos 1-9 de la guía contra el servidor HTTP real (incluye 10 peticiones simultáneas).
