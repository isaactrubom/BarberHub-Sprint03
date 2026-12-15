# Guion de la demostración E2E (≤ 3 minutos)

**Vídeo: testing/E2E_BarberHub_Sprint03.mp4** (1:42). Grabado el 15/12/2026 con el backend real: Android (cliente) y escritorio (recepción) en paralelo. Álex reserva Fade con Rubén hoy a las 14:30 (BH-2612-0162) y aparece en la agenda con el aviso; en Android esa hora de Rubén ya sale «Ocupada»; recepción reserva por teléfono a Marta Vidal con Carlos a la misma hora (BH-2612-0163): dos barberos a la vez; Álex cancela la de Rubén y su franja vuelve a estar libre en el escritorio.
La reserva con Carlos la hace recepción porque un mismo cliente no puede tener dos reservas a la vez (CLIENTE_OCUPADO).

**Preparación:** BD recién instalada (`barberhub.sql` crea reservas de demo para hoy), API en marcha, escritorio con sesión de Laura en la **Agenda de hoy**, emulador con la app y sesión de **Álex**.

| Tiempo | Acción | Qué se ve |
|---|---|---|
| 0:00 | Escritorio: agenda de hoy | Una columna por barbero (Carlos, Rubén, Mateo) con su jornada |
| 0:20 | Android: Servicios → Fade → Reservar → **Rubén** → hoy → 17:00 → Confirmar | «¡Reserva confirmada!» con código BH-… |
| 0:50 | Escritorio, sin tocar nada (≤ 8 s) | Aviso «Nueva reserva desde la app» y bloque en la columna de **Rubén** con «NUEVA · DESDE LA APP» |
| 1:10 | Escritorio: Nueva reserva → Teléfono → Marta Vidal → Corte clásico → **Carlos** → hoy → 17:00 → Confirmar | Se acepta: dos barberos a la misma hora (caso 1) |
| 1:40 | Escritorio: Nueva reserva con **Rubén** a las 17:00 | La franja sale «Ocupada»; si se fuerza (otra pestaña), error **FRANJA_OCUPADA** identificando la reserva y proponiendo otros barberos (caso 2/7) |
| 2:10 | Android: Mis reservas → la de Rubén → Cancelar | Estado «Cancelada» |
| 2:30 | Escritorio (≤ 8 s) | La franja de Rubén vuelve a «Libre» (caso 4) |
| 2:50 | Fin | Todo pasa por la misma API y la misma BD |

Pruebas automáticas que respaldan cada paso: `backend/.../ReservasMultiBarberoTest` (casos 1-9 por HTTP) y `testing/bd/test_reglas_bd.py`. Resultados en `testing/resultados/`.

Verificado en este entorno: reserva creada por la API como cliente con la agenda de escritorio abierta → aviso y bloque nuevos (ver `documentation/capturas/desktop/D20b_agenda_reserva_llega_desde_app.png`).

Verificado con Android (15/12/2026, emulador API 35): reserva Fade → Rubén → hoy 17:00 confirmada en la app a las 11:32:22 y visible en la agenda de escritorio a las 11:32:23 con el aviso «Nueva reserva desde la app»; cancelada después desde la app y franja libre otra vez (ver `documentation/capturas/e2e/`).
