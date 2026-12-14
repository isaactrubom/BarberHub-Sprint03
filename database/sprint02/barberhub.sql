-- =====================================================================
--  BarberHub · Sprint 02 · Base de datos
--  Proyecto Intermodular DAM · Grupo 2DAM-G02
--  Motor: MariaDB 10.11 (probado). La sintaxis también existe en MySQL 8.0.16+,
--  pero el script no se ha probado en MySQL.
--
--  Ejecución desde cero:
--      mariadb -u root -p < barberhub.sql      (o  mysql -u root -p < barberhub.sql)
--
--  El script:
--    1. Elimina y crea la base de datos "barberhub".
--    2. Crea las tablas con PK, FK, UNIQUE, NOT NULL, CHECK e índices.
--    3. Crea la vista de agenda y los procedimientos de disponibilidad,
--       creación atómica de reservas y cancelación.
--    4. Inserta datos ficticios de prueba (barbería Navaja Studio, los mismos
--       que aparecen en el prototipo de Figma del Sprint 01).
--
--  Contraseña de todos los usuarios con cuenta en los datos de prueba:
--      Barber2026!   (almacenada solo como hash bcrypt, coste 10)
-- =====================================================================

-- Fuerza UTF-8 en la conexión: algunos clientes (p. ej., la consola mariadb/mysql)
-- usan latin1 por defecto y guardarían mal los acentos (Álex, Iván, Gràcia...).
SET NAMES utf8mb4;

DROP DATABASE IF EXISTS barberhub;
CREATE DATABASE barberhub
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE barberhub;

-- ---------------------------------------------------------------------
-- 1. TABLAS
-- ---------------------------------------------------------------------

-- Barbería. Se modela como entidad para poder ampliar a varias barberías
-- en el futuro; en esta entrega solo existe una (Navaja Studio).
CREATE TABLE barberia (
    id_barberia          INT UNSIGNED      NOT NULL AUTO_INCREMENT,
    nombre               VARCHAR(80)       NOT NULL,
    descripcion          VARCHAR(255)      NULL,
    direccion            VARCHAR(150)      NOT NULL,
    telefono             VARCHAR(20)       NOT NULL,
    email                VARCHAR(120)      NOT NULL,
    intervalo_franja_min TINYINT UNSIGNED  NOT NULL DEFAULT 30,
    activa               BOOLEAN           NOT NULL DEFAULT TRUE,
    fecha_alta           DATETIME          NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_barberia PRIMARY KEY (id_barberia),
    CONSTRAINT uq_barberia_email UNIQUE (email),
    CONSTRAINT ck_barberia_intervalo CHECK (intervalo_franja_min IN (10, 15, 20, 30, 60)),
    CONSTRAINT ck_barberia_email CHECK (email LIKE '%_@_%._%')
) ENGINE = InnoDB;

-- Horario de apertura por día de la semana (1 = lunes ... 7 = domingo).
-- Un día sin fila significa que la barbería está cerrada ese día.
CREATE TABLE horario_barberia (
    id_horario    INT UNSIGNED     NOT NULL AUTO_INCREMENT,
    id_barberia   INT UNSIGNED     NOT NULL,
    dia_semana    TINYINT UNSIGNED NOT NULL,
    hora_apertura TIME             NOT NULL,
    hora_cierre   TIME             NOT NULL,
    CONSTRAINT pk_horario PRIMARY KEY (id_horario),
    CONSTRAINT uq_horario_dia UNIQUE (id_barberia, dia_semana),
    CONSTRAINT fk_horario_barberia FOREIGN KEY (id_barberia)
        REFERENCES barberia (id_barberia)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT ck_horario_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horario_rango CHECK (hora_cierre > hora_apertura)
) ENGINE = InnoDB;

-- Roles de la aplicación (tabla de referencia).
CREATE TABLE rol (
    id_rol      TINYINT UNSIGNED NOT NULL,
    codigo      VARCHAR(20)      NOT NULL,
    descripcion VARCHAR(100)     NOT NULL,
    CONSTRAINT pk_rol PRIMARY KEY (id_rol),
    CONSTRAINT uq_rol_codigo UNIQUE (codigo)
) ENGINE = InnoDB;

-- Usuarios: clientes (app Android) y personal de recepción (app escritorio).
--   estado = 'ACTIVA'      -> cuenta con acceso (email + contraseña obligatorios)
--   estado = 'BLOQUEADA'   -> cuenta sin acceso temporalmente
--   estado = 'SIN_CUENTA'  -> cliente dado de alta por recepción para una reserva
--                             telefónica/presencial; no puede iniciar sesión y
--                             el teléfono es obligatorio para poder contactarle.
--   id_barberia: obligatorio para el personal (lo controla la API), NULL en clientes,
--   porque un cliente puede reservar en cualquier barbería de la plataforma.
CREATE TABLE usuario (
    id_usuario     INT UNSIGNED     NOT NULL AUTO_INCREMENT,
    id_rol         TINYINT UNSIGNED NOT NULL,
    id_barberia    INT UNSIGNED     NULL,
    nombre         VARCHAR(60)      NOT NULL,
    apellidos      VARCHAR(100)     NOT NULL,
    email          VARCHAR(120)     NULL,
    password_hash  VARCHAR(255)     NULL,
    telefono       VARCHAR(20)      NULL,
    avatar_url     VARCHAR(255)     NULL,
    estado         ENUM('ACTIVA', 'BLOQUEADA', 'SIN_CUENTA') NOT NULL DEFAULT 'ACTIVA',
    fecha_registro DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_usuario PRIMARY KEY (id_usuario),
    CONSTRAINT uq_usuario_email UNIQUE (email),
    CONSTRAINT fk_usuario_rol FOREIGN KEY (id_rol)
        REFERENCES rol (id_rol)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_usuario_barberia FOREIGN KEY (id_barberia)
        REFERENCES barberia (id_barberia)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT ck_usuario_email CHECK (email IS NULL OR email LIKE '%_@_%._%'),
    CONSTRAINT ck_usuario_telefono CHECK (telefono IS NULL OR telefono REGEXP '^\\+?[0-9 ]{9,19}$'),
    CONSTRAINT ck_usuario_cuenta CHECK (
        (estado = 'SIN_CUENTA' AND password_hash IS NULL AND telefono IS NOT NULL)
        OR
        (estado <> 'SIN_CUENTA' AND password_hash IS NOT NULL AND email IS NOT NULL)
    )
) ENGINE = InnoDB;

CREATE INDEX idx_usuario_nombre   ON usuario (apellidos, nombre);
CREATE INDEX idx_usuario_telefono ON usuario (telefono);

-- Servicios del catálogo. No se borran: se desactivan (activo = FALSE) para
-- conservar el historial de reservas.
CREATE TABLE servicio (
    id_servicio        INT UNSIGNED      NOT NULL AUTO_INCREMENT,
    id_barberia        INT UNSIGNED      NOT NULL,
    nombre             VARCHAR(80)       NOT NULL,
    descripcion        VARCHAR(255)      NOT NULL,
    precio             DECIMAL(6,2)      NOT NULL,
    duracion_min       SMALLINT UNSIGNED NOT NULL,
    activo             BOOLEAN           NOT NULL DEFAULT TRUE,
    fecha_creacion     DATETIME          NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_modificacion DATETIME          NULL ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_servicio PRIMARY KEY (id_servicio),
    CONSTRAINT uq_servicio_nombre UNIQUE (id_barberia, nombre),
    CONSTRAINT fk_servicio_barberia FOREIGN KEY (id_barberia)
        REFERENCES barberia (id_barberia)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT ck_servicio_precio CHECK (precio >= 0 AND precio <= 999.99),
    CONSTRAINT ck_servicio_duracion CHECK (duracion_min BETWEEN 5 AND 240)
) ENGINE = InnoDB;

CREATE INDEX idx_servicio_activo ON servicio (id_barberia, activo);

-- Reservas (agenda compartida entre la app Android y la de escritorio).
--   hora_fin y precio se guardan como "foto" del servicio en el momento de reservar:
--   si después cambia la duración o el precio del servicio, la reserva ya hecha
--   no cambia de franja ni de importe.
--   bloquea_franja: columna generada (1 si la reserva ocupa franja, NULL si está
--   cancelada). Con el índice UNIQUE impide, a nivel de base de datos, dos reservas
--   no canceladas que empiecen a la misma hora; los NULL no chocan entre sí, así que
--   las canceladas no bloquean. El solapamiento parcial se controla en sp_crear_reserva.
CREATE TABLE reserva (
    id_reserva         INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    codigo             VARCHAR(16)   NULL,
    id_barberia        INT UNSIGNED  NOT NULL,
    id_cliente         INT UNSIGNED  NOT NULL,
    id_servicio        INT UNSIGNED  NOT NULL,
    fecha              DATE          NOT NULL,
    hora_inicio        TIME          NOT NULL,
    hora_fin           TIME          NOT NULL,
    precio             DECIMAL(6,2)  NOT NULL,
    estado             ENUM('CONFIRMADA', 'REALIZADA', 'CANCELADA') NOT NULL DEFAULT 'CONFIRMADA',
    origen             ENUM('APP', 'TELEFONO', 'PRESENCIAL') NOT NULL,
    observaciones      VARCHAR(255)  NULL,
    id_creador         INT UNSIGNED  NOT NULL,
    fecha_creacion     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_cancelacion  DATETIME      NULL,
    fecha_modificacion DATETIME      NULL ON UPDATE CURRENT_TIMESTAMP,
    bloquea_franja     TINYINT AS (IF(estado = 'CANCELADA', NULL, 1)) STORED,
    CONSTRAINT pk_reserva PRIMARY KEY (id_reserva),
    CONSTRAINT uq_reserva_codigo UNIQUE (codigo),
    CONSTRAINT uq_reserva_franja_activa UNIQUE (id_barberia, fecha, hora_inicio, bloquea_franja),
    CONSTRAINT fk_reserva_barberia FOREIGN KEY (id_barberia)
        REFERENCES barberia (id_barberia)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_reserva_cliente FOREIGN KEY (id_cliente)
        REFERENCES usuario (id_usuario)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_reserva_servicio FOREIGN KEY (id_servicio)
        REFERENCES servicio (id_servicio)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_reserva_creador FOREIGN KEY (id_creador)
        REFERENCES usuario (id_usuario)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT ck_reserva_horas CHECK (hora_fin > hora_inicio),
    CONSTRAINT ck_reserva_precio CHECK (precio >= 0),
    CONSTRAINT ck_reserva_cancelacion CHECK (
        (estado = 'CANCELADA' AND fecha_cancelacion IS NOT NULL)
        OR (estado <> 'CANCELADA' AND fecha_cancelacion IS NULL)
    )
) ENGINE = InnoDB;

CREATE INDEX idx_reserva_agenda  ON reserva (id_barberia, fecha, hora_inicio);
CREATE INDEX idx_reserva_cliente ON reserva (id_cliente, fecha);

-- ---------------------------------------------------------------------
-- 2. VISTA DE AGENDA (app de escritorio: agenda diaria, listado y búsquedas)
-- ---------------------------------------------------------------------
CREATE VIEW vw_agenda AS
SELECT  r.id_reserva,
        r.codigo,
        r.id_barberia,
        r.fecha,
        r.hora_inicio,
        r.hora_fin,
        r.estado,
        r.origen,
        r.precio,
        r.observaciones,
        r.fecha_creacion,
        r.fecha_cancelacion,
        c.id_usuario                     AS id_cliente,
        CONCAT(c.nombre, ' ', c.apellidos) AS cliente,
        c.email                          AS cliente_email,
        c.telefono                       AS cliente_telefono,
        s.id_servicio,
        s.nombre                         AS servicio,
        s.duracion_min,
        cr.id_usuario                    AS id_creador,
        CONCAT(cr.nombre, ' ', cr.apellidos) AS creador,
        rc.codigo                        AS rol_creador
FROM reserva r
JOIN usuario  c  ON c.id_usuario  = r.id_cliente
JOIN servicio s  ON s.id_servicio = r.id_servicio
JOIN usuario  cr ON cr.id_usuario = r.id_creador
JOIN rol      rc ON rc.id_rol     = cr.id_rol;

-- ---------------------------------------------------------------------
-- 3. PROCEDIMIENTOS: LÓGICA COMÚN DE DISPONIBILIDAD
--    La API (para las dos aplicaciones) llama siempre a estos procedimientos,
--    de modo que la regla de franjas es única.
--    Los errores se lanzan con SIGNAL SQLSTATE '45000' y un MESSAGE_TEXT con el
--    formato  CODIGO_ERROR: mensaje  que la API traduce a un código HTTP.
--    p_ahora permite fijar el "momento actual" (pruebas); si es NULL se usa NOW().
-- ---------------------------------------------------------------------
DELIMITER $$

-- 3.1 Disponibilidad de franjas para un servicio y un día.
--     Devuelve una fila por franja con estado:
--       LIBRE    -> se puede reservar el servicio a esa hora
--       OCUPADA  -> la franja está dentro de una reserva no cancelada
--       NO_CABE  -> la franja está libre, pero el servicio se solaparía con la
--                   siguiente reserva o terminaría después del cierre
--       PASADA   -> la hora ya ha pasado
--     Si la barbería cierra ese día, devuelve 0 filas.
CREATE PROCEDURE sp_disponibilidad (
    IN p_id_servicio INT UNSIGNED,
    IN p_fecha       DATE,
    IN p_ahora       DATETIME
)
BEGIN
    DECLARE v_id_barberia INT UNSIGNED;
    DECLARE v_duracion    SMALLINT UNSIGNED;
    DECLARE v_activo      BOOLEAN;
    DECLARE v_intervalo   TINYINT UNSIGNED;
    DECLARE v_apertura    TIME;
    DECLARE v_cierre      TIME;
    DECLARE v_ahora       DATETIME DEFAULT COALESCE(p_ahora, NOW());

    SELECT s.id_barberia, s.duracion_min, s.activo, b.intervalo_franja_min
      INTO v_id_barberia, v_duracion, v_activo, v_intervalo
      FROM servicio s
      JOIN barberia b ON b.id_barberia = s.id_barberia
     WHERE s.id_servicio = p_id_servicio;

    IF v_id_barberia IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SERVICIO_NO_ENCONTRADO: El servicio no existe';
    END IF;
    IF NOT v_activo THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SERVICIO_INACTIVO: El servicio no está disponible';
    END IF;

    SELECT hora_apertura, hora_cierre
      INTO v_apertura, v_cierre
      FROM horario_barberia
     WHERE id_barberia = v_id_barberia
       AND dia_semana  = WEEKDAY(p_fecha) + 1;

    WITH RECURSIVE franjas (hora) AS (
        SELECT v_apertura
         WHERE v_apertura IS NOT NULL
        UNION ALL
        SELECT ADDTIME(hora, SEC_TO_TIME(v_intervalo * 60))
          FROM franjas
         WHERE ADDTIME(hora, SEC_TO_TIME(v_intervalo * 60)) < v_cierre
    )
    SELECT  f.hora                                           AS hora_inicio,
            ADDTIME(f.hora, SEC_TO_TIME(v_duracion * 60))    AS hora_fin,
            CASE
                WHEN TIMESTAMP(p_fecha, f.hora) <= v_ahora THEN 'PASADA'
                WHEN EXISTS (SELECT 1 FROM reserva r
                              WHERE r.id_barberia = v_id_barberia
                                AND r.fecha = p_fecha
                                AND r.estado <> 'CANCELADA'
                                AND r.hora_inicio <= f.hora
                                AND r.hora_fin    >  f.hora) THEN 'OCUPADA'
                WHEN ADDTIME(f.hora, SEC_TO_TIME(v_duracion * 60)) > v_cierre THEN 'NO_CABE'
                WHEN EXISTS (SELECT 1 FROM reserva r
                              WHERE r.id_barberia = v_id_barberia
                                AND r.fecha = p_fecha
                                AND r.estado <> 'CANCELADA'
                                AND r.hora_inicio < ADDTIME(f.hora, SEC_TO_TIME(v_duracion * 60))
                                AND r.hora_fin    > f.hora) THEN 'NO_CABE'
                ELSE 'LIBRE'
            END                                              AS estado
      FROM franjas f
     ORDER BY f.hora;
END$$

-- 3.2 Creación atómica de una reserva (app Android y recepción).
--     Bloquea la fila de la barbería con SELECT ... FOR UPDATE: dos peticiones
--     simultáneas para la misma barbería se ejecutan una detrás de otra, y la
--     segunda ya ve la reserva de la primera y recibe FRANJA_OCUPADA.
CREATE PROCEDURE sp_crear_reserva (
    IN p_id_cliente    INT UNSIGNED,
    IN p_id_servicio   INT UNSIGNED,
    IN p_fecha         DATE,
    IN p_hora_inicio   TIME,
    IN p_origen        VARCHAR(10),
    IN p_id_creador    INT UNSIGNED,
    IN p_observaciones VARCHAR(255),
    IN p_ahora         DATETIME
)
BEGIN
    DECLARE v_id_barberia  INT UNSIGNED;
    DECLARE v_duracion     SMALLINT UNSIGNED;
    DECLARE v_precio       DECIMAL(6,2);
    DECLARE v_activo       BOOLEAN;
    DECLARE v_intervalo    TINYINT UNSIGNED;
    DECLARE v_apertura     TIME;
    DECLARE v_cierre       TIME;
    DECLARE v_hora_fin     TIME;
    DECLARE v_rol_cliente  VARCHAR(20);
    DECLARE v_estado_cli   VARCHAR(20);
    DECLARE v_rol_creador  VARCHAR(20);
    DECLARE v_barb_creador INT UNSIGNED;
    DECLARE v_bloqueo      INT UNSIGNED;
    DECLARE v_id_reserva   INT UNSIGNED;
    DECLARE v_ahora        DATETIME DEFAULT COALESCE(p_ahora, NOW());

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    -- Cliente
    SELECT r.codigo, u.estado INTO v_rol_cliente, v_estado_cli
      FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
     WHERE u.id_usuario = p_id_cliente;
    IF v_rol_cliente IS NULL OR v_rol_cliente <> 'CLIENTE' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'CLIENTE_NO_ENCONTRADO: El cliente no existe';
    END IF;
    IF v_estado_cli = 'BLOQUEADA' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'CLIENTE_BLOQUEADO: La cuenta del cliente está bloqueada';
    END IF;

    -- Servicio: existe y está activo
    SELECT s.id_barberia, s.duracion_min, s.precio, s.activo, b.intervalo_franja_min
      INTO v_id_barberia, v_duracion, v_precio, v_activo, v_intervalo
      FROM servicio s JOIN barberia b ON b.id_barberia = s.id_barberia
     WHERE s.id_servicio = p_id_servicio;
    IF v_id_barberia IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SERVICIO_NO_ENCONTRADO: El servicio no existe';
    END IF;
    IF NOT v_activo THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SERVICIO_INACTIVO: El servicio no está disponible';
    END IF;

    -- Origen coherente con quién crea la reserva
    SELECT r.codigo, u.id_barberia INTO v_rol_creador, v_barb_creador
      FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
     WHERE u.id_usuario = p_id_creador;
    IF p_origen = 'APP' AND (p_id_creador <> p_id_cliente) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ORIGEN_NO_VALIDO: Una reserva APP solo la puede crear el propio cliente';
    END IF;
    IF p_origen IN ('TELEFONO', 'PRESENCIAL')
       AND (v_rol_creador IS NULL OR v_rol_creador <> 'RECEPCION' OR v_barb_creador <> v_id_barberia) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ORIGEN_NO_VALIDO: Las reservas telefónicas o presenciales las crea recepción';
    END IF;
    IF p_origen NOT IN ('APP', 'TELEFONO', 'PRESENCIAL') OR p_origen IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ORIGEN_NO_VALIDO: Origen desconocido';
    END IF;

    -- Bloqueo de la agenda de la barbería (serializa las reservas concurrentes)
    SELECT id_barberia INTO v_bloqueo
      FROM barberia WHERE id_barberia = v_id_barberia
       FOR UPDATE;

    -- Fecha y hora válidas
    SET v_hora_fin = ADDTIME(p_hora_inicio, SEC_TO_TIME(v_duracion * 60));
    IF TIMESTAMP(p_fecha, p_hora_inicio) <= v_ahora THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FECHA_PASADA: No se puede reservar en una fecha u hora pasada';
    END IF;

    SELECT hora_apertura, hora_cierre INTO v_apertura, v_cierre
      FROM horario_barberia
     WHERE id_barberia = v_id_barberia AND dia_semana = WEEKDAY(p_fecha) + 1;
    IF v_apertura IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'DIA_CERRADO: La barbería está cerrada ese día';
    END IF;
    IF p_hora_inicio < v_apertura OR v_hora_fin > v_cierre THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FUERA_DE_HORARIO: El servicio no cabe dentro del horario de apertura';
    END IF;
    IF MOD(TIME_TO_SEC(p_hora_inicio) - TIME_TO_SEC(v_apertura), v_intervalo * 60) <> 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'HORA_NO_VALIDA: La hora debe coincidir con el inicio de una franja';
    END IF;

    -- Solapamiento con reservas no canceladas
    IF EXISTS (SELECT 1 FROM reserva
                WHERE id_barberia = v_id_barberia
                  AND fecha = p_fecha
                  AND estado <> 'CANCELADA'
                  AND hora_inicio < v_hora_fin
                  AND hora_fin    > p_hora_inicio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FRANJA_OCUPADA: La franja seleccionada ya no está disponible';
    END IF;

    INSERT INTO reserva (id_barberia, id_cliente, id_servicio, fecha, hora_inicio, hora_fin,
                         precio, estado, origen, observaciones, id_creador, fecha_creacion)
    VALUES (v_id_barberia, p_id_cliente, p_id_servicio, p_fecha, p_hora_inicio, v_hora_fin,
            v_precio, 'CONFIRMADA', p_origen, p_observaciones, p_id_creador, v_ahora);

    SET v_id_reserva = LAST_INSERT_ID();
    UPDATE reserva
       SET codigo = CONCAT('BH-', LPAD(YEAR(p_fecha) MOD 100, 2, '0'), LPAD(MONTH(p_fecha), 2, '0'),
                           '-', LPAD(v_id_reserva, 4, '0'))
     WHERE id_reserva = v_id_reserva;

    COMMIT;

    SELECT * FROM vw_agenda WHERE id_reserva = v_id_reserva;
END$$

-- 3.3 Cancelación de una reserva. Libera la franja (la reserva pasa a CANCELADA y
--     deja de contar en la disponibilidad).
--     Un cliente solo puede cancelar sus reservas; recepción, las de su barbería.
CREATE PROCEDURE sp_cancelar_reserva (
    IN p_id_reserva INT UNSIGNED,
    IN p_id_usuario INT UNSIGNED,
    IN p_ahora      DATETIME
)
BEGIN
    DECLARE v_id_cliente  INT UNSIGNED;
    DECLARE v_id_barberia INT UNSIGNED;
    DECLARE v_estado      VARCHAR(20);
    DECLARE v_inicio      DATETIME;
    DECLARE v_rol         VARCHAR(20);
    DECLARE v_barb_user   INT UNSIGNED;
    DECLARE v_ahora       DATETIME DEFAULT COALESCE(p_ahora, NOW());

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    SELECT id_cliente, id_barberia, estado, TIMESTAMP(fecha, hora_inicio)
      INTO v_id_cliente, v_id_barberia, v_estado, v_inicio
      FROM reserva WHERE id_reserva = p_id_reserva
       FOR UPDATE;
    IF v_id_cliente IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'RESERVA_NO_ENCONTRADA: La reserva no existe';
    END IF;

    SELECT r.codigo, u.id_barberia INTO v_rol, v_barb_user
      FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
     WHERE u.id_usuario = p_id_usuario;
    IF (v_rol = 'CLIENTE' AND v_id_cliente <> p_id_usuario)
       OR (v_rol = 'RECEPCION' AND v_barb_user <> v_id_barberia)
       OR v_rol IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SIN_PERMISO: No puedes gestionar esta reserva';
    END IF;

    IF v_estado <> 'CONFIRMADA' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ESTADO_NO_VALIDO: Solo se pueden cancelar reservas confirmadas';
    END IF;
    IF v_inicio <= v_ahora THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'RESERVA_PASADA: La reserva ya ha empezado o ha pasado';
    END IF;

    UPDATE reserva
       SET estado = 'CANCELADA', fecha_cancelacion = v_ahora
     WHERE id_reserva = p_id_reserva;

    COMMIT;

    SELECT * FROM vw_agenda WHERE id_reserva = p_id_reserva;
END$$

DELIMITER ;

-- ---------------------------------------------------------------------
-- 4. DATOS FICTICIOS DE PRUEBA
--    Mismos datos que el prototipo de Figma (Sprint 01). Día de la demo:
--    jueves 12/11/2026, 15:10. Los emails usan dominios reservados .example.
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

-- Reservas. Los id coinciden con los códigos del prototipo (BH-AAMM-NNNN).
INSERT INTO reserva (id_reserva, codigo, id_barberia, id_cliente, id_servicio, fecha, hora_inicio, hora_fin, precio, estado, origen, observaciones, id_creador, fecha_creacion, fecha_cancelacion) VALUES
    -- Historial de Álex Romero (M32) y de Laia Serra
    ( 12, 'BH-2609-0012', 1,  2, 1, '2026-09-04', '17:30', '18:00', 15.00, 'REALIZADA',  'APP',        NULL, 2, '2026-09-02 18:30:00', NULL),
    ( 31, 'BH-2609-0031', 1,  2, 4, '2026-09-19', '11:00', '11:20', 10.00, 'REALIZADA',  'APP',        NULL, 2, '2026-09-16 09:12:00', NULL),
    ( 87, 'BH-2610-0087', 1,  2, 3, '2026-10-14', '18:00', '19:00', 25.00, 'REALIZADA',  'APP',        NULL, 2, '2026-10-10 20:41:00', NULL),
    ( 98, 'BH-2611-0098', 1, 10, 5, '2026-11-11', '18:30', '18:50',  8.00, 'REALIZADA',  'APP',        NULL, 10, '2026-11-08 12:00:00', NULL),
    -- Agenda del jueves 12/11/2026 (D10, D20, D30)
    (104, 'BH-2611-0104', 1,  6, 1, '2026-11-12', '10:00', '10:30', 15.00, 'REALIZADA',  'TELEFONO',   NULL, 1, '2026-11-10 10:05:00', NULL),
    (109, 'BH-2611-0109', 1,  7, 4, '2026-11-12', '10:30', '10:50', 10.00, 'REALIZADA',  'APP',        NULL, 7, '2026-11-10 21:30:00', NULL),
    (117, 'BH-2611-0117', 1,  9, 1, '2026-11-12', '11:00', '11:30', 15.00, 'CANCELADA',  'APP',        NULL, 9, '2026-11-11 08:20:00', '2026-11-12 09:02:00'),
    (120, 'BH-2611-0120', 1,  8, 3, '2026-11-12', '12:00', '13:00', 25.00, 'REALIZADA',  'PRESENCIAL', 'Cliente sin cuenta, ha venido al local.', 1, '2026-11-12 11:55:00', NULL),
    (128, 'BH-2611-0128', 1,  3, 2, '2026-11-12', '16:00', '16:45', 18.00, 'CONFIRMADA', 'APP',        NULL, 3, '2026-11-11 19:10:00', NULL),
    (131, 'BH-2611-0131', 1,  5, 1, '2026-11-12', '19:00', '19:30', 15.00, 'CONFIRMADA', 'PRESENCIAL', NULL, 1, '2026-11-09 17:15:00', NULL),
    (139, 'BH-2611-0139', 1,  4, 3, '2026-11-12', '18:00', '19:00', 25.00, 'CONFIRMADA', 'TELEFONO',   'Prefiere que le llamen si hay retraso.', 1, '2026-11-12 13:40:00', NULL),
    (142, 'BH-2611-0142', 1,  2, 2, '2026-11-12', '17:00', '17:45', 18.00, 'CONFIRMADA', 'APP',        NULL, 2, '2026-11-12 15:12:00', NULL),
    -- Reservas futuras (diciembre 2026) para probar "próximas" y cancelaciones
    (143, 'BH-2612-0143', 1,  2, 1, '2026-12-03', '18:00', '18:30', 15.00, 'CONFIRMADA', 'APP',        NULL, 2, '2026-11-20 10:00:00', NULL),
    (144, 'BH-2612-0144', 1,  6, 3, '2026-12-03', '18:30', '19:30', 25.00, 'CONFIRMADA', 'TELEFONO',   NULL, 1, '2026-11-21 12:30:00', NULL),
    (145, 'BH-2612-0145', 1, 10, 2, '2026-12-05', '10:00', '10:45', 18.00, 'CONFIRMADA', 'APP',        NULL, 10, '2026-11-22 09:45:00', NULL),
    (146, 'BH-2612-0146', 1,  7, 1, '2026-12-01', '12:30', '13:00', 15.00, 'CANCELADA',  'TELEFONO',   NULL, 1, '2026-11-18 17:00:00', '2026-11-23 10:15:00');

-- Fin del script
