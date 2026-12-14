
-- Barberías que no tengan ningún barbero (no es el caso de Navaja Studio)
INSERT INTO barbero (id_barberia, nombre, apellidos, especialidad)
SELECT b.id_barberia, 'Barbero', 'principal', NULL
  FROM barberia b
 WHERE NOT EXISTS (SELECT 1 FROM barbero x WHERE x.id_barberia = b.id_barberia);
INSERT INTO horario_barbero (id_barbero, dia_semana, hora_inicio, hora_fin)
SELECT x.id_barbero, h.dia_semana, h.hora_apertura, h.hora_cierre
  FROM barbero x JOIN horario_barberia h ON h.id_barberia = x.id_barberia
 WHERE NOT EXISTS (SELECT 1 FROM horario_barbero hb WHERE hb.id_barbero = x.id_barbero);

-- ---------------------------------------------------------------------
-- 3. RESERVA: nuevo barbero asignado y restricción de franja por barbero
-- ---------------------------------------------------------------------
ALTER TABLE reserva ADD COLUMN id_barbero INT UNSIGNED NULL AFTER id_barberia;

UPDATE reserva r
   SET r.id_barbero = (SELECT MIN(b.id_barbero) FROM barbero b WHERE b.id_barberia = r.id_barberia);

ALTER TABLE reserva
    MODIFY id_barbero INT UNSIGNED NOT NULL,
    DROP INDEX uq_reserva_franja_activa,
    ADD CONSTRAINT uq_reserva_franja_activa UNIQUE (id_barbero, fecha, hora_inicio, bloquea_franja),
    ADD CONSTRAINT fk_reserva_barbero FOREIGN KEY (id_barbero, id_barberia)
        REFERENCES barbero (id_barbero, id_barberia)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    ADD INDEX idx_reserva_barbero (id_barbero, fecha, hora_inicio);
