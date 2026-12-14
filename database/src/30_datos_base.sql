-- ---------------------------------------------------------------------
-- 3. DATOS FICTICIOS DE PRUEBA
--    Datos del Sprint 02 (los mismos del prototipo de Figma) + barberos.
--    Todas las reservas del Sprint 02 se asignan a Carlos Navarro (barbero 1):
--    antes había una sola agenda sin solapes, así que en un único barbero siguen
--    siendo válidas. Las reservas 147-149 son nuevas y muestran varios barberos
--    trabajando a la vez el jueves 12/11/2026.
-- ---------------------------------------------------------------------

INSERT INTO rol (id_rol, codigo, descripcion) VALUES
    (1, 'CLIENTE',   'Cliente de la app Android'),
    (2, 'RECEPCION', 'Personal de recepción de la app de escritorio');

INSERT INTO barberia (id_barberia, nombre, descripcion, direccion, telefono, email, intervalo_franja_min, fecha_alta) VALUES
    (1, 'Navaja Studio',
        'Barbería urbana en Gràcia dedicada a cortes clásicos, fades y cuidado de la barba.',
        'C/ de Verdi 42, 08012 Barcelona', '930 000 111', 'hola@navajastudio.example', 30,
        '2026-09-01 09:00:00');

-- Lunes a viernes 10:00-20:00, sábado 10:00-14:00, domingo cerrado (sin fila)
INSERT INTO horario_barberia (id_barberia, dia_semana, hora_apertura, hora_cierre) VALUES
    (1, 1, '10:00', '20:00'),
    (1, 2, '10:00', '20:00'),
    (1, 3, '10:00', '20:00'),
    (1, 4, '10:00', '20:00'),
    (1, 5, '10:00', '20:00'),
    (1, 6, '10:00', '14:00');

INSERT INTO usuario (id_usuario, id_rol, id_barberia, nombre, apellidos, email, password_hash, telefono, avatar_url, estado, fecha_registro) VALUES
    ( 1, 2, 1,    'Laura',  'Gómez',    'laura.gomez@navajastudio.example', '$2b$10$4HMjlPP2FA6UGJpHoHjZwuPboFKikcROCQjGkpwzzJvlYJlZbSYGC', '930 000 112', NULL, 'ACTIVA', '2026-09-01 09:30:00'),
    ( 2, 1, NULL, 'Álex',   'Romero',   'alex.romero@mail.example',  '$2b$10$gEMGlO27I6uBFTNrwbITfOr/AXi4yizfFCbbw.Z0lno2g6FKhXteS', '600 000 101', NULL, 'ACTIVA', '2026-09-02 18:20:00'),
    ( 3, 1, NULL, 'Iván',   'Soto',     'ivan.soto@mail.example',    '$2b$10$0SCVmkRt.ot8GcljmsFb6uVxnzfAu11Cyi7u5V.ZIsewgtV/vkqNm', '600 000 102', '/uploads/avatars/3.jpg', 'ACTIVA', '2026-09-10 12:05:00'),
    ( 4, 1, NULL, 'Marta',  'Vidal',    NULL,                        NULL,                                                           '600 000 103', NULL, 'SIN_CUENTA', '2026-11-05 11:40:00'),
    ( 5, 1, NULL, 'Hugo',   'Martín',   NULL,                        NULL,                                                           '600 000 104', NULL, 'SIN_CUENTA', '2026-11-09 17:15:00'),
    ( 6, 1, NULL, 'Jordi',  'Puig',     'jordi.puig@mail.example',   '$2b$10$dvRtpw6tPE8W2JTSIj0d0Oajqs9LqbWXiQXVcK/dKx2CxyUQA1R8e', '600 000 105', NULL, 'ACTIVA', '2026-09-15 20:10:00'),
    ( 7, 1, NULL, 'Sergio', 'Lara',     'sergio.lara@mail.example',  '$2b$10$YoS7fqRHeiIP.xnjNDAS8OrRn5oCZPGimjpwpAnfl4h3p.LnJxSq6', NULL,          NULL, 'ACTIVA', '2026-10-01 09:00:00'),
    ( 8, 1, NULL, 'Pau',    'Ferrer',   NULL,                        NULL,                                                           '600 000 106', NULL, 'SIN_CUENTA', '2026-11-12 11:55:00'),
    ( 9, 1, NULL, 'Dani',   'Ruiz',     'dani.ruiz@mail.example',    '$2b$10$eID16BWdZPPA2W0IeZJ0dOSVkypRfW55/rPoO3pVlrHmT0ayuSUBu', '600 000 107', NULL, 'ACTIVA', '2026-10-20 16:45:00'),
    (10, 1, NULL, 'Laia',   'Serra',    'laia.serra@mail.example',   '$2b$10$Sn2/byo.4pn7myd8cqwEbuy9ItIVN/qNDEc0q.dmhuixz.JT6V8B6', '600 000 108', NULL, 'ACTIVA', '2026-10-28 10:30:00'),
    (11, 1, NULL, 'Nora',   'Castells', 'nora.castells@mail.example','$2b$10$7AI8Kz9nDLdeICpE0qKsaeS8cfUMyVPYGGRA/.ZzD/bp8CvrhbucK', '600 000 109', NULL, 'BLOQUEADA', '2026-10-03 13:00:00');

INSERT INTO servicio (id_servicio, id_barberia, nombre, descripcion, precio, duracion_min, activo, fecha_creacion) VALUES
    (1, 1, 'Corte clásico',        'Corte a tijera y máquina con lavado y peinado.',       15.00, 30, TRUE,  '2026-09-01 10:00:00'),
    (2, 1, 'Fade',                 'Degradado a máquina con acabado a tijera.',            18.00, 45, TRUE,  '2026-09-01 10:00:00'),
    (3, 1, 'Corte + barba',        'Corte completo y barba con toalla caliente.',          25.00, 60, TRUE,  '2026-09-01 10:00:00'),
    (4, 1, 'Arreglo de barba',     'Perfilado y recorte con navaja.',                      10.00, 20, TRUE,  '2026-09-01 10:00:00'),
    (5, 1, 'Lavado + peinado',     'Lavado, masaje capilar y peinado.',                     8.00, 20, TRUE,  '2026-09-01 10:00:00'),
    (6, 1, 'Corte infantil',       'Para menores de 12 años.',                             12.00, 30, TRUE,  '2026-09-01 10:00:00'),
    (7, 1, 'Afeitado tradicional', 'Afeitado completo con navaja y toalla caliente.',      14.00, 30, FALSE, '2026-09-01 10:00:00');
