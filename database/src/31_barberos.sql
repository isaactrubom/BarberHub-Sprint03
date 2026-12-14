-- Barberos, jornadas, ausencias y días especiales (Sprint 03).
INSERT INTO barbero (id_barbero, id_barberia, nombre, apellidos, foto_url, especialidad, activo, fecha_alta) VALUES
    (1, 1, 'Carlos', 'Navarro', NULL, 'Fades y degradados',            TRUE,  '2026-09-01 09:00:00'),
    (2, 1, 'Rubén',  'Ortega',  NULL, 'Barba y afeitado clásico',      TRUE,  '2026-09-01 09:00:00'),
    (3, 1, 'Mateo',  'Ríos',    NULL, 'Cortes clásicos e infantiles',  TRUE,  '2026-10-01 09:00:00'),
    (4, 1, 'Sergi',  'Mas',     NULL, 'Color y diseño',                FALSE, '2026-09-15 09:00:00');

-- Carlos: lunes a sábado, todo el horario de apertura
-- Rubén: martes a sábado (libra los lunes)
-- Mateo: lunes a viernes solo por la tarde (14:00-20:00) y sábado por la mañana
-- Sergi: inactivo (no admite reservas aunque tenga horario)
INSERT INTO horario_barbero (id_barbero, dia_semana, hora_inicio, hora_fin) VALUES
    (1, 1, '10:00', '20:00'), (1, 2, '10:00', '20:00'), (1, 3, '10:00', '20:00'),
    (1, 4, '10:00', '20:00'), (1, 5, '10:00', '20:00'), (1, 6, '10:00', '14:00'),
    (2, 2, '10:00', '20:00'), (2, 3, '10:00', '20:00'), (2, 4, '10:00', '20:00'),
    (2, 5, '10:00', '20:00'), (2, 6, '10:00', '14:00'),
    (3, 1, '14:00', '20:00'), (3, 2, '14:00', '20:00'), (3, 3, '14:00', '20:00'),
    (3, 4, '14:00', '20:00'), (3, 5, '14:00', '20:00'), (3, 6, '10:00', '14:00'),
    (4, 1, '10:00', '20:00'), (4, 2, '10:00', '20:00'), (4, 3, '10:00', '20:00');

-- Vacaciones de Rubén en Navidad
INSERT INTO ausencia_barbero (id_barbero, fecha_inicio, fecha_fin, motivo) VALUES
    (2, '2026-12-28', '2027-01-03', 'Vacaciones de Navidad');

-- Festivos y horarios especiales de la barbería
INSERT INTO dia_especial (id_barberia, fecha, cerrado, hora_apertura, hora_cierre, descripcion) VALUES
    (1, '2026-12-08', TRUE,  NULL,    NULL,    'Inmaculada Concepción'),
    (1, '2026-12-24', FALSE, '10:00', '14:00', 'Nochebuena: solo mañana'),
    (1, '2026-12-25', TRUE,  NULL,    NULL,    'Navidad'),
    (1, '2026-12-26', TRUE,  NULL,    NULL,    'Sant Esteve'),
    (1, '2026-12-31', FALSE, '10:00', '14:00', 'Nochevieja: solo mañana'),
    (1, '2027-01-01', TRUE,  NULL,    NULL,    'Año Nuevo'),
    (1, '2027-01-06', TRUE,  NULL,    NULL,    'Reyes');
