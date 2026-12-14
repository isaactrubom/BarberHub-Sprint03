# BarberHub Recepción (JavaFX 21 · MVVM)

`api/` cliente HTTP asíncrono (CompletableFuture) + cliente demo · `modelo/Dto.java` DTOs del contrato · `estado/EstadoUi` (cargando/éxito/error/vacío) · `vistamodelo/` ViewModels con Properties · `vista/` pantallas.

```bash
mvn javafx:run                                   # desarrollo
mvn package && java -jar target/barberhub-recepcion.jar [--api=http://host:8080/api/v1] [--demo]
mvn test                                         # pruebas SDD de los DTOs contra el contrato
```
El JAR incluye JavaFX para Windows y Linux (Java 21 necesario). La agenda se refresca cada 8 s: las reservas hechas desde Android aparecen solas, marcadas como «NUEVA · DESDE LA APP», con un aviso.
