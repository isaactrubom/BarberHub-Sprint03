
-- ---------------------------------------------------------------------
-- 5. COMPROBACIONES (deben salir: 0 sin barbero, 0 solapes)
-- ---------------------------------------------------------------------
SELECT COUNT(*) AS reservas_totales,
       SUM(id_barbero IS NULL) AS reservas_sin_barbero
  FROM reserva;
SELECT COUNT(*) AS solapes_mismo_barbero
  FROM reserva a JOIN reserva b
    ON a.id_barbero = b.id_barbero AND a.fecha = b.fecha AND a.id_reserva < b.id_reserva
   AND a.estado <> 'CANCELADA' AND b.estado <> 'CANCELADA'
   AND a.hora_inicio < b.hora_fin AND a.hora_fin > b.hora_inicio;
SELECT id_barbero, CONCAT(nombre, ' ', apellidos) AS barbero, activo FROM barbero;

-- Fin de la migración
