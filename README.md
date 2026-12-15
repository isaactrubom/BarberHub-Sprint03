# BarberHub · Sprint 03 · 2DAM-G02

Reservas para barberías con **varios barberos**: app **Android** para clientes, app de **escritorio** para recepción y una **API REST** que comparten, siguiendo la metodología **SDD** (el contrato OpenAPI es la única fuente de verdad).

| Carpeta | Contenido |
|---|---|
| `database/` | `barberhub.sql` (instalación desde cero), `migracion_sprint02_a_sprint03.sql`, `crear_usuario_app.sql`, diagrama ER, script del Sprint 02 |
| `backend/` | API Spring Boot 3.5 (Java 21) + pruebas de contrato y de los casos 1-9 |
| `api/` | `barberhub_openapi.yaml` (contrato v3) y colección Postman |
| `desktop/` | App de recepción JavaFX 21 (MVVM) |
| `mobile/` | App de clientes Kotlin + Jetpack Compose (MVVM) |
| `entregables/` | `barberhub-api.jar`, `barberhub-recepcion.jar` y `BarberHub.apk` listos para usar |
| `testing/` | Pruebas de BD, resultados (JUnit XML), guion E2E |
| `documentation/` | Memoria técnica, diagramas y capturas reales |
| `presentation/` | Presentación de la defensa |

## Volver a compilar los ejecutables (opcional)

`entregables/` ya trae el APK y los JAR compilados. Si cambias el código, regenéralos así (Java 21, Maven y Android SDK):

```bash
mkdir -p entregables
(cd backend && mvn package -DskipTests) && cp backend/target/barberhub-api.jar entregables/
(cd desktop && mvn package -DskipTests) && cp desktop/target/barberhub-recepcion.jar entregables/
(cd mobile && ./gradlew assembleRelease) && cp mobile/app/build/outputs/apk/release/app-release.apk entregables/BarberHub.apk
```

## Puesta en marcha (5 minutos)

```bash
# 1. Base de datos (MariaDB 10.11)
mariadb -u root -p < database/barberhub.sql
mariadb -u root -p < database/crear_usuario_app.sql

# 2. API  (http://localhost:8080/api/v1 · Swagger UI en /api/v1/swagger-ui.html)
java -jar entregables/barberhub-api.jar --spring.profiles.active=dev

# 3. Escritorio (recepción): laura.gomez@navajastudio.example / Barber2026!
java -jar entregables/barberhub-recepcion.jar

# 4. Android: instalar entregables/BarberHub.apk en el emulador (usa 10.0.2.2)
#    Cliente de prueba: alex.romero@mail.example / Barber2026!
#    En un móvil real: en la bienvenida, pulsar "Servidor" y poner http://IP-DEL-PC:8080/api/v1/
#    (el APK release solo permite HTTP hacia 10.0.2.2/localhost: para la IP del PC usa el APK debug o HTTPS)
```

Sin backend: `java -jar entregables/barberhub-recepcion.jar --demo` (datos simulados del contrato).

## Estado real (comprobado)

| Pieza | Estado | Pruebas ejecutadas |
|---|---|---|
| BD multi-barbero + migración | Funciona | 23 pruebas pytest (casos 1-7, triggers, migración) ✅ |
| API REST | Funciona | 25 JUnit: contrato OpenAPI en cada respuesta + casos 1-9 por HTTP ✅ |
| Escritorio | Funciona con backend real | 78 pruebas SDD de DTOs ✅ · capturas reales · sincronización vista en directo |
| Android | Funciona con backend real | 2 pruebas SDD (todos los ejemplos del contrato) ✅ · probada en emulador (Pixel 6, API 35): registro, login, reserva, mis reservas, cancelación, negocio y perfil ✅ · capturas en `documentation/capturas/android/` |

Vídeo: testing/E2E_BarberHub_Sprint03.mp4 (demostración E2E real, 1:42: Android y escritorio en paralelo).

Git: rama `sprint03-multibarbero` sobre la base del Sprint 02 (`main`).
