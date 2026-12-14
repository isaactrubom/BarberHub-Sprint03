-- Reservas del Sprint 02 (ids = códigos del prototipo BH-AAMM-NNNN)
INSERT INTO reserva (id_reserva, codigo, id_barberia, id_barbero, id_cliente, id_servicio, fecha, hora_inicio, hora_fin, precio, estado, origen, observaciones, id_creador, fecha_creacion, fecha_cancelacion) VALUES
    -- Historial de Álex Romero (M32) y de Laia Serra
    (  12, 'BH-2609-0012', 1, 1,  2, 1, '2026-09-04', '17:30', '18:00', 15.00, 'REALIZADA',  'APP',        NULL, 2, '2026-09-02 18:30:00', NULL),
    (  31, 'BH-2609-0031', 1, 1,  2, 4, '2026-09-19', '11:00', '11:20', 10.00, 'REALIZADA',  'APP',        NULL, 2, '2026-09-16 09:12:00', NULL),
    (  87, 'BH-2610-0087', 1, 1,  2, 3, '2026-10-14', '18:00', '19:00', 25.00, 'REALIZADA',  'APP',        NULL, 2, '2026-10-10 20:41:00', NULL),
    (  98, 'BH-2611-0098', 1, 1, 10, 5, '2026-11-11', '18:30', '18:50',  8.00, 'REALIZADA',  'APP',        NULL, 10, '2026-11-08 12:00:00', NULL),
    -- Agenda del jueves 12/11/2026 (D10, D20, D30)
    ( 104, 'BH-2611-0104', 1, 1,  6, 1, '2026-11-12', '10:00', '10:30', 15.00, 'REALIZADA',  'TELEFONO',   NULL, 1, '2026-11-10 10:05:00', NULL),
    ( 109, 'BH-2611-0109', 1, 1,  7, 4, '2026-11-12', '10:30', '10:50', 10.00, 'REALIZADA',  'APP',        NULL, 7, '2026-11-10 21:30:00', NULL),
    ( 117, 'BH-2611-0117', 1, 1,  9, 1, '2026-11-12', '11:00', '11:30', 15.00, 'CANCELADA',  'APP',        NULL, 9, '2026-11-11 08:20:00', '2026-11-12 09:02:00'),
    ( 120, 'BH-2611-0120', 1, 1,  8, 3, '2026-11-12', '12:00', '13:00', 25.00, 'REALIZADA',  'PRESENCIAL', 'Cliente sin cuenta, ha venido al local.', 1, '2026-11-12 11:55:00', NULL),
    ( 128, 'BH-2611-0128', 1, 1,  3, 2, '2026-11-12', '16:00', '16:45', 18.00, 'CONFIRMADA', 'APP',        NULL, 3, '2026-11-11 19:10:00', NULL),
    ( 131, 'BH-2611-0131', 1, 1,  5, 1, '2026-11-12', '19:00', '19:30', 15.00, 'CONFIRMADA', 'PRESENCIAL', NULL, 1, '2026-11-09 17:15:00', NULL),
    ( 139, 'BH-2611-0139', 1, 1,  4, 3, '2026-11-12', '18:00', '19:00', 25.00, 'CONFIRMADA', 'TELEFONO',   'Prefiere que le llamen si hay retraso.', 1, '2026-11-12 13:40:00', NULL),
    ( 142, 'BH-2611-0142', 1, 1,  2, 2, '2026-11-12', '17:00', '17:45', 18.00, 'CONFIRMADA', 'APP',        NULL, 2, '2026-11-12 15:12:00', NULL),
    -- Reservas futuras (diciembre 2026) para probar "próximas" y cancelaciones
    ( 143, 'BH-2612-0143', 1, 1,  2, 1, '2026-12-03', '18:00', '18:30', 15.00, 'CONFIRMADA', 'APP',        NULL, 2, '2026-11-20 10:00:00', NULL),
    ( 144, 'BH-2612-0144', 1, 1,  6, 3, '2026-12-03', '18:30', '19:30', 25.00, 'CONFIRMADA', 'TELEFONO',   NULL, 1, '2026-11-21 12:30:00', NULL),
    ( 145, 'BH-2612-0145', 1, 1, 10, 2, '2026-12-05', '10:00', '10:45', 18.00, 'CONFIRMADA', 'APP',        NULL, 10, '2026-11-22 09:45:00', NULL),
    ( 146, 'BH-2612-0146', 1, 1,  7, 1, '2026-12-01', '12:30', '13:00', 15.00, 'CANCELADA',  'TELEFONO',   NULL, 1, '2026-11-18 17:00:00', '2026-11-23 10:15:00');


-- Reservas nuevas del Sprint 03: el jueves 12/11 trabajan tres barberos a la vez.
-- La 148 (Rubén, 17:00) coincide en hora con la 142 (Carlos, 17:00): es válido.
INSERT INTO reserva (id_reserva, codigo, id_barberia, id_barbero, id_cliente, id_servicio, fecha, hora_inicio, hora_fin, precio, estado, origen, observaciones, id_creador, fecha_creacion, fecha_cancelacion) VALUES
    (147, 'BH-2611-0147', 1, 2, 10, 4, '2026-11-12', '11:00', '11:20', 10.00, 'REALIZADA',  'APP',      NULL, 10, '2026-11-10 09:00:00', NULL),
    (148, 'BH-2611-0148', 1, 2,  9, 3, '2026-11-12', '17:00', '18:00', 25.00, 'CONFIRMADA', 'TELEFONO', NULL, 1,  '2026-11-11 18:30:00', NULL),
    (149, 'BH-2611-0149', 1, 3,  7, 1, '2026-11-12', '16:00', '16:30', 15.00, 'CONFIRMADA', 'APP',      NULL, 7,  '2026-11-11 20:05:00', NULL);
