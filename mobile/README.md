# BarberHub Android (Kotlin · Jetpack Compose · MVVM)

`data/remoto` (Retrofit + DTOs kotlinx.serialization del contrato) · `data/local/AlmacenSesion` (token en EncryptedSharedPreferences con clave del Keystore) · `data/repo` (repositorio real y demo, errores centralizados) · `ui/*` pantallas + ViewModels (StateFlow, 4 estados).

```bash
./gradlew assembleDebug                                    # emulador (API en 10.0.2.2)
./gradlew assembleDebug -Pbarberhub.api=http://192.168.1.50:8080/api/v1/   # móvil real
./gradlew assembleDebug -Pbarberhub.demo=true              # sin backend (ejemplos del contrato)
./gradlew testDebugUnitTest                                # pruebas SDD
```
Abrir la carpeta `mobile/` con Android Studio (JDK 17+). HTTP en claro solo está permitido en la variante debug (`src/debug/res/xml`); release exige HTTPS.

Flujo de reserva: Servicio → **Barbero** → Fecha (solo días en que abre la barbería y trabaja el barbero) → Hora (franjas de ese barbero, se refrescan cada 20 s) → Revisar → Confirmada. Mis reservas se refresca cada 15 s y con «deslizar para actualizar».

**Verificado (15/12/2026):** probada en emulador Pixel 6 (Android 15, API 35) con el APK release y el backend real: registro, login, catálogo, reserva en 4 pasos, Mis reservas, detalle, cancelación, Negocio y Perfil. Capturas en `documentation/capturas/android/`. El APK release solo permite HTTP hacia 10.0.2.2/localhost; para un móvil real en la red local usa el APK debug o HTTPS.
