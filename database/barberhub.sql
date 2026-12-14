-- =====================================================================
--  BarberHub · Sprint 03 · Base de datos (instalación desde cero)
--  Proyecto Intermodular DAM · Grupo 2DAM-G02
--  Motor: MariaDB 10.11 (probado).
--
--  Ejecución:
--      mariadb -u root -p < barberhub.sql
--
--  Novedad del Sprint 03: VARIOS BARBEROS POR BARBERÍA. Cada reserva pertenece
--  a un barbero y la disponibilidad se calcula por barbero. Dos barberos pueden
--  tener reservas a la misma hora; un mismo barbero no puede tener dos reservas
--  solapadas.
--
--  Si ya tienes la BD del Sprint 02 con datos, NO uses este script (borra la
--  BD): usa migracion_sprint02_a_sprint03.sql.
--
--  Contraseña de todos los usuarios con cuenta en los datos de prueba:
--      Barber2026!   (almacenada solo como hash bcrypt, coste 10)
--  ARCHIVO GENERADO por build_sql.py a partir de database/src. No editar a mano.
-- =====================================================================

SET NAMES utf8mb4;

DROP DATABASE IF EXISTS barberhub;
CREATE DATABASE barberhub
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE barberhub;

-- ---------------------------------------------------------------------
-- 1. TABLAS
-- ---------------------------------------------------------------------

-- Barbería. En el Sprint 02 ya era una entidad; se mantiene igual.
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

-- Horario de apertura semanal (1 = lunes ... 7 = domingo). Sin fila = cerrado.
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

-- [NUEVA Sprint 03] Días especiales de la barbería: festivos (cerrado) u horario
-- distinto al semanal (p. ej. Nochevieja de 10:00 a 14:00). Prevalece sobre
-- horario_barberia ese día. Justificación: el horario semanal no puede expresar
-- excepciones por fecha, y la guía pide gestionar festivos.
CREATE TABLE dia_especial (
    id_dia_especial INT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_barberia     INT UNSIGNED NOT NULL,
    fecha           DATE         NOT NULL,
    cerrado         BOOLEAN      NOT NULL DEFAULT TRUE,
    hora_apertura   TIME         NULL,
    hora_cierre     TIME         NULL,
    descripcion     VARCHAR(100) NOT NULL,
    CONSTRAINT pk_dia_especial PRIMARY KEY (id_dia_especial),
    CONSTRAINT uq_dia_especial UNIQUE (id_barberia, fecha),
    CONSTRAINT fk_dia_especial_barberia FOREIGN KEY (id_barberia)
        REFERENCES barberia (id_barberia)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT ck_dia_especial_horas CHECK (
        (cerrado = TRUE  AND hora_apertura IS NULL AND hora_cierre IS NULL)
        OR
        (cerrado = FALSE AND hora_apertura IS NOT NULL AND hora_cierre IS NOT NULL
                         AND hora_cierre > hora_apertura)
    )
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
-- Sin cambios respecto al Sprint 02 (ver comentarios de estados allí).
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

-- [NUEVA Sprint 03] Barberos (profesionales) de cada barbería.
-- No son usuarios de la plataforma: no inician sesión en ninguna app, por eso
-- son una entidad propia y no un rol de usuario. No se borran: se desactivan
-- (activo = FALSE) para conservar su historial de reservas.
-- uq_barbero_barberia (id_barbero, id_barberia) permite que reserva tenga una
-- FK compuesta y la BD garantice que el barbero es de la misma barbería.
CREATE TABLE barbero (
    id_barbero   INT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_barberia  INT UNSIGNED NOT NULL,
    nombre       VARCHAR(60)  NOT NULL,
    apellidos    VARCHAR(100) NOT NULL,
    foto_url     VARCHAR(255) NULL,
    especialidad VARCHAR(100) NULL,
    activo       BOOLEAN      NOT NULL DEFAULT TRUE,
    fecha_alta   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_barbero PRIMARY KEY (id_barbero),
    CONSTRAINT uq_barbero_barberia UNIQUE (id_barbero, id_barberia),
    CONSTRAINT fk_barbero_barberia FOREIGN KEY (id_barberia)
        REFERENCES barberia (id_barberia)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE = InnoDB;

CREATE INDEX idx_barbero_activo ON barbero (id_barberia, activo);

-- [NUEVA Sprint 03] Jornada semanal de cada barbero (1 = lunes ... 7 = domingo).
-- Sin fila = ese día no trabaja. La franja reservable es la intersección entre
-- la jornada del barbero y el horario (o día especial) de la barbería.
-- Justificación: cada profesional tiene su propio turno (mañana, tarde, sábados).
CREATE TABLE horario_barbero (
    id_horario_barbero INT UNSIGNED     NOT NULL AUTO_INCREMENT,
    id_barbero         INT UNSIGNED     NOT NULL,
    dia_semana         TINYINT UNSIGNED NOT NULL,
    hora_inicio        TIME             NOT NULL,
    hora_fin           TIME             NOT NULL,
    CONSTRAINT pk_horario_barbero PRIMARY KEY (id_horario_barbero),
    CONSTRAINT uq_horario_barbero_dia UNIQUE (id_barbero, dia_semana),
    CONSTRAINT fk_horario_barbero FOREIGN KEY (id_barbero)
        REFERENCES barbero (id_barbero)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT ck_horario_barbero_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horario_barbero_rango CHECK (hora_fin > hora_inicio)
) ENGINE = InnoDB;

-- [NUEVA Sprint 03] Ausencias de un barbero por días completos: vacaciones,
-- bajas o días libres sueltos. Justificación: son excepciones con fecha que la
-- jornada semanal no puede representar. Una sola tabla cubre "vacaciones" y
-- "excepciones de disponibilidad"; los festivos de toda la barbería van en
-- dia_especial para no repetirlos barbero a barbero.
CREATE TABLE ausencia_barbero (
    id_ausencia  INT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_barbero   INT UNSIGNED NOT NULL,
    fecha_inicio DATE         NOT NULL,
    fecha_fin    DATE         NOT NULL,
    motivo       VARCHAR(100) NOT NULL,
    CONSTRAINT pk_ausencia PRIMARY KEY (id_ausencia),
    CONSTRAINT fk_ausencia_barbero FOREIGN KEY (id_barbero)
        REFERENCES barbero (id_barbero)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT ck_ausencia_rango CHECK (fecha_fin >= fecha_inicio)
) ENGINE = InnoDB;

CREATE INDEX idx_ausencia_barbero ON ausencia_barbero (id_barbero, fecha_inicio, fecha_fin);

-- Servicios del catálogo (sin cambios). No se borran: se desactivan.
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

-- Reservas. [CAMBIO Sprint 03] Cada reserva pertenece a un barbero concreto.
--   - id_barbero NOT NULL + FK compuesta (id_barbero, id_barberia): el barbero
--     existe y es de la misma barbería que la reserva.
--   - uq_reserva_franja_activa pasa de (id_barberia, ...) a (id_barbero, ...):
--     dos barberos distintos pueden tener reservas a la misma hora, pero un
--     barbero no puede tener dos reservas activas que empiecen a la misma hora.
--   - El solapamiento parcial (11:00-11:30 frente a 11:15-11:45) lo impiden el
--     procedimiento sp_crear_reserva (con bloqueo de la fila del barbero) y,
--     como segunda barrera, los triggers trg_reserva_solape_*.
CREATE TABLE reserva (
    id_reserva         INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    codigo             VARCHAR(16)   NULL,
    id_barberia        INT UNSIGNED  NOT NULL,
    id_barbero         INT UNSIGNED  NOT NULL,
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
    CONSTRAINT uq_reserva_franja_activa UNIQUE (id_barbero, fecha, hora_inicio, bloquea_franja),
    CONSTRAINT fk_reserva_barberia FOREIGN KEY (id_barberia)
        REFERENCES barberia (id_barberia)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_reserva_barbero FOREIGN KEY (id_barbero, id_barberia)
        REFERENCES barbero (id_barbero, id_barberia)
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
CREATE INDEX idx_reserva_barbero ON reserva (id_barbero, fecha, hora_inicio);
CREATE INDEX idx_reserva_cliente ON reserva (id_cliente, fecha);

-- ---------------------------------------------------------------------
-- 2. VISTA, PROCEDIMIENTOS Y TRIGGERS (lógica común de disponibilidad)
--    La API llama siempre a estos procedimientos, venga la petición de la app
--    Android o de la de escritorio, así la regla de franjas es única.
--    Errores: SIGNAL SQLSTATE '45000' con MESSAGE_TEXT "CODIGO: mensaje"; la API
--    traduce CODIGO a un estado HTTP.
--    p_ahora fija el "momento actual" (pruebas); si es NULL se usa NOW().
--    Este bloque se puede ejecutar sobre una BD existente (DROP ... IF EXISTS).
-- ---------------------------------------------------------------------

DROP VIEW IF EXISTS vw_agenda;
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
        r.fecha_modificacion,
        c.id_usuario                         AS id_cliente,
        CONCAT(c.nombre, ' ', c.apellidos)   AS cliente,
        c.email                              AS cliente_email,
        c.telefono                           AS cliente_telefono,
        s.id_servicio,
        s.nombre                             AS servicio,
        TIMESTAMPDIFF(MINUTE, r.hora_inicio, r.hora_fin) AS duracion_min,
        b.id_barbero,
        CONCAT(b.nombre, ' ', b.apellidos)   AS barbero,
        b.foto_url                           AS barbero_foto_url,
        cr.id_usuario                        AS id_creador,
        CONCAT(cr.nombre, ' ', cr.apellidos) AS creador,
        rc.codigo                            AS rol_creador
FROM reserva r
JOIN usuario  c  ON c.id_usuario  = r.id_cliente
JOIN servicio s  ON s.id_servicio = r.id_servicio
JOIN barbero  b  ON b.id_barbero  = r.id_barbero
JOIN usuario  cr ON cr.id_usuario = r.id_creador
JOIN rol      rc ON rc.id_rol     = cr.id_rol;

DROP PROCEDURE IF EXISTS sp_calcular_jornada;
DROP PROCEDURE IF EXISTS sp_jornada_barbero;
DROP FUNCTION  IF EXISTS fn_motivo_jornada;
DROP PROCEDURE IF EXISTS sp_disponibilidad;
DROP PROCEDURE IF EXISTS sp_crear_reserva;
DROP PROCEDURE IF EXISTS sp_cancelar_reserva;
DROP PROCEDURE IF EXISTS sp_reasignar_reserva;
DROP PROCEDURE IF EXISTS sp_cargar_demo;
DROP TRIGGER   IF EXISTS trg_reserva_solape_ins;
DROP TRIGGER   IF EXISTS trg_reserva_solape_upd;

DELIMITER $$

-- 2.1 Jornada efectiva de un barbero en una fecha.
--     o_apertura/o_cierre: horario de la barbería ese día (día especial o semanal).
--     o_inicio/o_fin: franja en la que el barbero atiende (intersección).
--     o_motivo: NULL si trabaja; si no, CERRADO, FESTIVO, NO_TRABAJA o AUSENCIA.
CREATE PROCEDURE sp_calcular_jornada (
    IN  p_id_barbero INT UNSIGNED,
    IN  p_fecha      DATE,
    OUT o_apertura   TIME,
    OUT o_cierre     TIME,
    OUT o_inicio     TIME,
    OUT o_fin        TIME,
    OUT o_motivo     VARCHAR(20)
)
proc: BEGIN
    DECLARE v_barberia    INT UNSIGNED;
    DECLARE v_esp_cerrado BOOLEAN;
    DECLARE v_esp_ap      TIME;
    DECLARE v_esp_ci      TIME;
    DECLARE v_b_ini       TIME;
    DECLARE v_b_fin       TIME;
    DECLARE v_ausencias   INT DEFAULT 0;
    DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;

    SET o_apertura = NULL, o_cierre = NULL, o_inicio = NULL, o_fin = NULL, o_motivo = NULL;

    SELECT id_barberia INTO v_barberia FROM barbero WHERE id_barbero = p_id_barbero;

    SELECT cerrado, hora_apertura, hora_cierre
      INTO v_esp_cerrado, v_esp_ap, v_esp_ci
      FROM dia_especial
     WHERE id_barberia = v_barberia AND fecha = p_fecha;

    IF v_esp_cerrado IS NOT NULL THEN
        IF v_esp_cerrado THEN
            SET o_motivo = 'FESTIVO';
            LEAVE proc;
        END IF;
        SET o_apertura = v_esp_ap, o_cierre = v_esp_ci;
    ELSE
        SELECT hora_apertura, hora_cierre INTO o_apertura, o_cierre
          FROM horario_barberia
         WHERE id_barberia = v_barberia AND dia_semana = WEEKDAY(p_fecha) + 1;
        IF o_apertura IS NULL THEN
            SET o_motivo = 'CERRADO';
            LEAVE proc;
        END IF;
    END IF;

    SELECT hora_inicio, hora_fin INTO v_b_ini, v_b_fin
      FROM horario_barbero
     WHERE id_barbero = p_id_barbero AND dia_semana = WEEKDAY(p_fecha) + 1;
    IF v_b_ini IS NULL THEN
        SET o_motivo = 'NO_TRABAJA';
        LEAVE proc;
    END IF;

    SELECT COUNT(*) INTO v_ausencias
      FROM ausencia_barbero
     WHERE id_barbero = p_id_barbero AND p_fecha BETWEEN fecha_inicio AND fecha_fin;
    IF v_ausencias > 0 THEN
        SET o_motivo = 'AUSENCIA';
        LEAVE proc;
    END IF;

    SET o_inicio = GREATEST(o_apertura, v_b_ini),
        o_fin    = LEAST(o_cierre, v_b_fin);
    IF o_inicio >= o_fin THEN
        SET o_motivo = 'NO_TRABAJA', o_inicio = NULL, o_fin = NULL;
    END IF;
END$$

-- 2.2 Versión consultable de la jornada (la usa la API para la agenda y la
--     cabecera de disponibilidad).
CREATE PROCEDURE sp_jornada_barbero (
    IN p_id_barbero INT UNSIGNED,
    IN p_fecha      DATE
)
BEGIN
    DECLARE v_ap, v_ci, v_ini, v_fin TIME;
    DECLARE v_motivo VARCHAR(20);
    CALL sp_calcular_jornada(p_id_barbero, p_fecha, v_ap, v_ci, v_ini, v_fin, v_motivo);
    SELECT v_ap AS hora_apertura, v_ci AS hora_cierre,
           v_ini AS hora_inicio, v_fin AS hora_fin, v_motivo AS motivo;
END$$

-- 2.3 Motivo por el que un barbero no atiende un día (NULL = sí atiende).
CREATE FUNCTION fn_motivo_jornada (
    p_id_barbero INT UNSIGNED,
    p_fecha      DATE
) RETURNS VARCHAR(20)
READS SQL DATA
BEGIN
    DECLARE v_ap, v_ci, v_ini, v_fin TIME;
    DECLARE v_motivo VARCHAR(20);
    CALL sp_calcular_jornada(p_id_barbero, p_fecha, v_ap, v_ci, v_ini, v_fin, v_motivo);
    RETURN v_motivo;
END$$

-- 2.4 Disponibilidad de un barbero para un servicio y un día.
--     Una fila por franja (cada intervalo_franja_min desde la apertura) dentro
--     de la jornada del barbero, con estado:
--       LIBRE    -> se puede reservar el servicio a esa hora con ese barbero
--       OCUPADA  -> la franja está dentro de una reserva no cancelada del barbero
--       NO_CABE  -> libre, pero el servicio se solaparía con la siguiente reserva
--                   del barbero o acabaría después del fin de su jornada
--       PASADA   -> la hora ya ha pasado
--     Si el barbero no atiende ese día, devuelve 0 filas.
CREATE PROCEDURE sp_disponibilidad (
    IN p_id_servicio INT UNSIGNED,
    IN p_id_barbero  INT UNSIGNED,
    IN p_fecha       DATE,
    IN p_ahora       DATETIME
)
BEGIN
    DECLARE v_id_barberia INT UNSIGNED;
    DECLARE v_duracion    SMALLINT UNSIGNED;
    DECLARE v_activo      BOOLEAN;
    DECLARE v_intervalo   TINYINT UNSIGNED;
    DECLARE v_b_barberia  INT UNSIGNED;
    DECLARE v_b_activo    BOOLEAN;
    DECLARE v_ap, v_ci, v_ini, v_fin TIME;
    DECLARE v_motivo      VARCHAR(20);
    DECLARE v_ahora       DATETIME DEFAULT COALESCE(p_ahora, NOW());
    DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;

    SELECT s.id_barberia, s.duracion_min, s.activo, b.intervalo_franja_min
      INTO v_id_barberia, v_duracion, v_activo, v_intervalo
      FROM servicio s JOIN barberia b ON b.id_barberia = s.id_barberia
     WHERE s.id_servicio = p_id_servicio;
    IF v_id_barberia IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SERVICIO_NO_ENCONTRADO: El servicio no existe';
    END IF;
    IF NOT v_activo THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SERVICIO_INACTIVO: El servicio no está disponible';
    END IF;

    SELECT id_barberia, activo INTO v_b_barberia, v_b_activo
      FROM barbero WHERE id_barbero = p_id_barbero;
    IF v_b_barberia IS NULL OR v_b_barberia <> v_id_barberia THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_NO_ENCONTRADO: El barbero no existe en esta barbería';
    END IF;
    IF NOT v_b_activo THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_INACTIVO: El barbero no admite reservas';
    END IF;

    CALL sp_calcular_jornada(p_id_barbero, p_fecha, v_ap, v_ci, v_ini, v_fin, v_motivo);
    IF v_motivo IS NOT NULL THEN
        SET v_ap = NULL;   -- no genera franjas
    END IF;

    WITH RECURSIVE franjas (hora) AS (
        SELECT v_ap
         WHERE v_ap IS NOT NULL
        UNION ALL
        SELECT ADDTIME(hora, SEC_TO_TIME(v_intervalo * 60))
          FROM franjas
         WHERE ADDTIME(hora, SEC_TO_TIME(v_intervalo * 60)) < v_ci
    )
    SELECT  f.hora                                           AS hora_inicio,
            ADDTIME(f.hora, SEC_TO_TIME(v_duracion * 60))    AS hora_fin,
            CASE
                WHEN TIMESTAMP(p_fecha, f.hora) <= v_ahora THEN 'PASADA'
                WHEN EXISTS (SELECT 1 FROM reserva r
                              WHERE r.id_barbero = p_id_barbero
                                AND r.fecha = p_fecha
                                AND r.estado <> 'CANCELADA'
                                AND r.hora_inicio <= f.hora
                                AND r.hora_fin    >  f.hora) THEN 'OCUPADA'
                WHEN ADDTIME(f.hora, SEC_TO_TIME(v_duracion * 60)) > v_fin THEN 'NO_CABE'
                WHEN EXISTS (SELECT 1 FROM reserva r
                              WHERE r.id_barbero = p_id_barbero
                                AND r.fecha = p_fecha
                                AND r.estado <> 'CANCELADA'
                                AND r.hora_inicio < ADDTIME(f.hora, SEC_TO_TIME(v_duracion * 60))
                                AND r.hora_fin    > f.hora) THEN 'NO_CABE'
                ELSE 'LIBRE'
            END                                              AS estado
      FROM franjas f
     WHERE f.hora >= v_ini AND f.hora < v_fin
     ORDER BY f.hora;
END$$

-- 2.5 Creación atómica de una reserva (app Android y recepción).
--     Concurrencia: lo PRIMERO que hace la transacción es bloquear la fila del
--     barbero (SELECT ... FOR UPDATE). Dos peticiones para el mismo barbero se
--     ejecutan una detrás de otra y la segunda ya ve la reserva de la primera
--     (FRANJA_OCUPADA). Peticiones para barberos distintos no se esperan entre
--     sí. Después se bloquea la fila del cliente para que un mismo cliente no
--     pueda reservar dos franjas solapadas con dos barberos a la vez.
CREATE PROCEDURE sp_crear_reserva (
    IN p_id_cliente    INT UNSIGNED,
    IN p_id_servicio   INT UNSIGNED,
    IN p_id_barbero    INT UNSIGNED,
    IN p_fecha         DATE,
    IN p_hora_inicio   TIME,
    IN p_origen        VARCHAR(10),
    IN p_id_creador    INT UNSIGNED,
    IN p_observaciones VARCHAR(255),
    IN p_ahora         DATETIME
)
BEGIN
    DECLARE v_b_barberia   INT UNSIGNED;
    DECLARE v_b_activo     BOOLEAN;
    DECLARE v_cli_rol      TINYINT UNSIGNED;
    DECLARE v_cli_estado   VARCHAR(20);
    DECLARE v_id_barberia  INT UNSIGNED;
    DECLARE v_duracion     SMALLINT UNSIGNED;
    DECLARE v_precio       DECIMAL(6,2);
    DECLARE v_activo       BOOLEAN;
    DECLARE v_intervalo    TINYINT UNSIGNED;
    DECLARE v_hora_fin     TIME;
    DECLARE v_rol_creador  VARCHAR(20);
    DECLARE v_barb_creador INT UNSIGNED;
    DECLARE v_ap, v_ci, v_ini, v_fin TIME;
    DECLARE v_motivo       VARCHAR(20);
    DECLARE v_id_reserva   INT UNSIGNED;
    DECLARE v_ahora        DATETIME DEFAULT COALESCE(p_ahora, NOW());

    DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    -- 1. Bloqueo del barbero (serializa las reservas de ESE barbero)
    SELECT id_barberia, activo INTO v_b_barberia, v_b_activo
      FROM barbero WHERE id_barbero = p_id_barbero
       FOR UPDATE;

    -- 2. Bloqueo del cliente (evita que reserve dos franjas solapadas a la vez)
    SELECT id_rol, estado INTO v_cli_rol, v_cli_estado
      FROM usuario WHERE id_usuario = p_id_cliente
       FOR UPDATE;
    IF v_cli_rol IS NULL OR v_cli_rol <> (SELECT id_rol FROM rol WHERE codigo = 'CLIENTE') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'CLIENTE_NO_ENCONTRADO: El cliente no existe';
    END IF;
    IF v_cli_estado = 'BLOQUEADA' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'CLIENTE_BLOQUEADO: La cuenta del cliente está bloqueada';
    END IF;

    -- 3. Servicio: existe y está activo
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

    -- 4. Barbero: existe, es de la misma barbería y está activo
    IF v_b_barberia IS NULL OR v_b_barberia <> v_id_barberia THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_NO_ENCONTRADO: El barbero no existe en esta barbería';
    END IF;
    IF NOT v_b_activo THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_INACTIVO: El barbero no admite reservas';
    END IF;

    -- 5. Origen coherente con quién crea la reserva
    IF p_origen IS NULL OR p_origen NOT IN ('APP', 'TELEFONO', 'PRESENCIAL') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ORIGEN_NO_VALIDO: Origen desconocido';
    END IF;
    SELECT r.codigo, u.id_barberia INTO v_rol_creador, v_barb_creador
      FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
     WHERE u.id_usuario = p_id_creador;
    IF p_origen = 'APP' AND p_id_creador <> p_id_cliente THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ORIGEN_NO_VALIDO: Una reserva APP solo la puede crear el propio cliente';
    END IF;
    IF p_origen IN ('TELEFONO', 'PRESENCIAL')
       AND (v_rol_creador IS NULL OR v_rol_creador <> 'RECEPCION' OR v_barb_creador <> v_id_barberia) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ORIGEN_NO_VALIDO: Las reservas telefónicas o presenciales las crea recepción';
    END IF;

    -- 6. Fecha y hora válidas dentro de la jornada del barbero
    SET v_hora_fin = ADDTIME(p_hora_inicio, SEC_TO_TIME(v_duracion * 60));
    IF p_fecha IS NULL OR p_hora_inicio IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FECHA_NO_VALIDA: Fecha u hora no válidas';
    END IF;
    IF TIMESTAMP(p_fecha, p_hora_inicio) <= v_ahora THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FECHA_PASADA: No se puede reservar en una fecha u hora pasada';
    END IF;
    CALL sp_calcular_jornada(p_id_barbero, p_fecha, v_ap, v_ci, v_ini, v_fin, v_motivo);
    IF v_motivo IN ('CERRADO', 'FESTIVO') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'DIA_CERRADO: La barbería está cerrada ese día';
    END IF;
    IF v_motivo IS NOT NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_NO_DISPONIBLE: El barbero no trabaja ese día';
    END IF;
    IF p_hora_inicio < v_ini OR v_hora_fin > v_fin THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FUERA_DE_HORARIO: El servicio no cabe dentro de la jornada del barbero';
    END IF;
    IF MOD(TIME_TO_SEC(p_hora_inicio) - TIME_TO_SEC(v_ap), v_intervalo * 60) <> 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'HORA_NO_VALIDA: La hora debe coincidir con el inicio de una franja';
    END IF;

    -- 7. Solapamientos (las reservas canceladas no cuentan). La condición
    --    inicio < fin_pedido AND fin > inicio_pedido cubre también las reservas
    --    que empiezan antes o terminan después de la franja pedida.
    IF EXISTS (SELECT 1 FROM reserva
                WHERE id_barbero = p_id_barbero
                  AND fecha = p_fecha
                  AND estado <> 'CANCELADA'
                  AND hora_inicio < v_hora_fin
                  AND hora_fin    > p_hora_inicio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FRANJA_OCUPADA: El barbero ya tiene una reserva en esa franja';
    END IF;
    IF EXISTS (SELECT 1 FROM reserva
                WHERE id_cliente = p_id_cliente
                  AND fecha = p_fecha
                  AND estado <> 'CANCELADA'
                  AND hora_inicio < v_hora_fin
                  AND hora_fin    > p_hora_inicio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'CLIENTE_OCUPADO: El cliente ya tiene otra reserva a esa hora';
    END IF;

    INSERT INTO reserva (id_barberia, id_barbero, id_cliente, id_servicio, fecha, hora_inicio,
                         hora_fin, precio, estado, origen, observaciones, id_creador, fecha_creacion)
    VALUES (v_id_barberia, p_id_barbero, p_id_cliente, p_id_servicio, p_fecha, p_hora_inicio,
            v_hora_fin, v_precio, 'CONFIRMADA', p_origen, p_observaciones, p_id_creador, v_ahora);

    SET v_id_reserva = LAST_INSERT_ID();
    UPDATE reserva
       SET codigo = CONCAT('BH-', LPAD(YEAR(p_fecha) MOD 100, 2, '0'), LPAD(MONTH(p_fecha), 2, '0'),
                           '-', LPAD(v_id_reserva, 4, '0'))
     WHERE id_reserva = v_id_reserva;

    COMMIT;

    SELECT * FROM vw_agenda WHERE id_reserva = v_id_reserva;
END$$

-- 2.6 Cancelación. Libera la franja (CANCELADA deja de contar).
--     Un cliente solo cancela sus reservas; recepción, las de su barbería.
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

    DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;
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
    IF v_rol IS NULL
       OR (v_rol = 'CLIENTE' AND v_id_cliente <> p_id_usuario)
       OR (v_rol = 'RECEPCION' AND v_barb_user <> v_id_barberia) THEN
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

-- 2.7 [NUEVO Sprint 03] Reasignación de una reserva por recepción: cambiar de
--     barbero y/o de fecha y hora conservando el código. Se aplica la misma
--     regla que al crear. Bloqueo: reserva -> barberos (en orden de id, en una
--     sola sentencia) -> cliente, para no provocar interbloqueos.
CREATE PROCEDURE sp_reasignar_reserva (
    IN p_id_reserva  INT UNSIGNED,
    IN p_id_barbero  INT UNSIGNED,
    IN p_fecha       DATE,
    IN p_hora_inicio TIME,
    IN p_id_usuario  INT UNSIGNED,
    IN p_ahora       DATETIME
)
BEGIN
    DECLARE v_id_barberia INT UNSIGNED;
    DECLARE v_barbero_ant INT UNSIGNED;
    DECLARE v_id_cliente  INT UNSIGNED;
    DECLARE v_estado      VARCHAR(20);
    DECLARE v_inicio      DATETIME;
    DECLARE v_duracion_s  INT;
    DECLARE v_rol         VARCHAR(20);
    DECLARE v_barb_user   INT UNSIGNED;
    DECLARE v_b_barberia  INT UNSIGNED;
    DECLARE v_b_activo    BOOLEAN;
    DECLARE v_intervalo   TINYINT UNSIGNED;
    DECLARE v_hora_fin    TIME;
    DECLARE v_ap, v_ci, v_ini, v_fin TIME;
    DECLARE v_motivo      VARCHAR(20);
    DECLARE v_dummy       INT;
    DECLARE v_ahora       DATETIME DEFAULT COALESCE(p_ahora, NOW());

    DECLARE CONTINUE HANDLER FOR NOT FOUND BEGIN END;
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    START TRANSACTION;

    SELECT id_barberia, id_barbero, id_cliente, estado, TIMESTAMP(fecha, hora_inicio),
           TIME_TO_SEC(hora_fin) - TIME_TO_SEC(hora_inicio)
      INTO v_id_barberia, v_barbero_ant, v_id_cliente, v_estado, v_inicio, v_duracion_s
      FROM reserva WHERE id_reserva = p_id_reserva
       FOR UPDATE;
    IF v_id_barberia IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'RESERVA_NO_ENCONTRADA: La reserva no existe';
    END IF;

    SELECT r.codigo, u.id_barberia INTO v_rol, v_barb_user
      FROM usuario u JOIN rol r ON r.id_rol = u.id_rol
     WHERE u.id_usuario = p_id_usuario;
    IF v_rol IS NULL OR v_rol <> 'RECEPCION' OR v_barb_user <> v_id_barberia THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'SIN_PERMISO: Solo recepción puede reasignar reservas';
    END IF;
    IF v_estado <> 'CONFIRMADA' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'ESTADO_NO_VALIDO: Solo se pueden reasignar reservas confirmadas';
    END IF;
    IF v_inicio <= v_ahora THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'RESERVA_PASADA: La reserva ya ha empezado o ha pasado';
    END IF;

    -- Bloqueo de los dos barberos en orden de clave primaria
    SELECT id_barbero INTO v_dummy FROM barbero
     WHERE id_barbero = LEAST(v_barbero_ant, p_id_barbero) FOR UPDATE;
    SELECT id_barbero INTO v_dummy FROM barbero
     WHERE id_barbero = GREATEST(v_barbero_ant, p_id_barbero) FOR UPDATE;
    SELECT id_usuario INTO v_dummy FROM usuario WHERE id_usuario = v_id_cliente FOR UPDATE;

    SELECT b.id_barberia, b.activo, ba.intervalo_franja_min
      INTO v_b_barberia, v_b_activo, v_intervalo
      FROM barbero b JOIN barberia ba ON ba.id_barberia = b.id_barberia
     WHERE b.id_barbero = p_id_barbero;
    IF v_b_barberia IS NULL OR v_b_barberia <> v_id_barberia THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_NO_ENCONTRADO: El barbero no existe en esta barbería';
    END IF;
    IF NOT v_b_activo THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_INACTIVO: El barbero no admite reservas';
    END IF;

    SET v_hora_fin = ADDTIME(p_hora_inicio, SEC_TO_TIME(v_duracion_s));
    IF TIMESTAMP(p_fecha, p_hora_inicio) <= v_ahora THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FECHA_PASADA: No se puede reservar en una fecha u hora pasada';
    END IF;
    CALL sp_calcular_jornada(p_id_barbero, p_fecha, v_ap, v_ci, v_ini, v_fin, v_motivo);
    IF v_motivo IN ('CERRADO', 'FESTIVO') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'DIA_CERRADO: La barbería está cerrada ese día';
    END IF;
    IF v_motivo IS NOT NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BARBERO_NO_DISPONIBLE: El barbero no trabaja ese día';
    END IF;
    IF p_hora_inicio < v_ini OR v_hora_fin > v_fin THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FUERA_DE_HORARIO: El servicio no cabe dentro de la jornada del barbero';
    END IF;
    IF MOD(TIME_TO_SEC(p_hora_inicio) - TIME_TO_SEC(v_ap), v_intervalo * 60) <> 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'HORA_NO_VALIDA: La hora debe coincidir con el inicio de una franja';
    END IF;
    IF EXISTS (SELECT 1 FROM reserva
                WHERE id_barbero = p_id_barbero AND fecha = p_fecha
                  AND estado <> 'CANCELADA' AND id_reserva <> p_id_reserva
                  AND hora_inicio < v_hora_fin AND hora_fin > p_hora_inicio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FRANJA_OCUPADA: El barbero ya tiene una reserva en esa franja';
    END IF;
    IF EXISTS (SELECT 1 FROM reserva
                WHERE id_cliente = v_id_cliente AND fecha = p_fecha
                  AND estado <> 'CANCELADA' AND id_reserva <> p_id_reserva
                  AND hora_inicio < v_hora_fin AND hora_fin > p_hora_inicio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'CLIENTE_OCUPADO: El cliente ya tiene otra reserva a esa hora';
    END IF;

    UPDATE reserva
       SET id_barbero = p_id_barbero, fecha = p_fecha,
           hora_inicio = p_hora_inicio, hora_fin = v_hora_fin
     WHERE id_reserva = p_id_reserva;

    COMMIT;

    SELECT * FROM vw_agenda WHERE id_reserva = p_id_reserva;
END$$

-- 2.8 Segunda barrera en la propia tabla: aunque alguien inserte o modifique
--     reservas sin pasar por los procedimientos, un barbero no puede quedar con
--     dos reservas activas solapadas.
CREATE TRIGGER trg_reserva_solape_ins
BEFORE INSERT ON reserva
FOR EACH ROW
BEGIN
    IF NEW.estado <> 'CANCELADA' AND EXISTS (
        SELECT 1 FROM reserva r
         WHERE r.id_barbero = NEW.id_barbero AND r.fecha = NEW.fecha
           AND r.estado <> 'CANCELADA'
           AND r.hora_inicio < NEW.hora_fin AND r.hora_fin > NEW.hora_inicio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FRANJA_OCUPADA: El barbero ya tiene una reserva en esa franja';
    END IF;
END$$

CREATE TRIGGER trg_reserva_solape_upd
BEFORE UPDATE ON reserva
FOR EACH ROW
BEGIN
    IF NEW.estado <> 'CANCELADA'
       AND (NEW.id_barbero <> OLD.id_barbero OR NEW.fecha <> OLD.fecha
            OR NEW.hora_inicio <> OLD.hora_inicio OR NEW.hora_fin <> OLD.hora_fin
            OR OLD.estado = 'CANCELADA')
       AND EXISTS (
        SELECT 1 FROM reserva r
         WHERE r.id_barbero = NEW.id_barbero AND r.fecha = NEW.fecha
           AND r.estado <> 'CANCELADA' AND r.id_reserva <> NEW.id_reserva
           AND r.hora_inicio < NEW.hora_fin AND r.hora_fin > NEW.hora_inicio) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'FRANJA_OCUPADA: El barbero ya tiene una reserva en esa franja';
    END IF;
END$$

-- 2.9 Datos de demostración para un día concreto (o, si p_fecha es NULL, el
--     primer día abierto a partir de hoy). Sirve para que la agenda de la demo
--     E2E nunca esté vacía sea cual sea el día de la defensa. Solo crea las
--     reservas de los barberos que trabajan ese día y que caben en su jornada.
--     Álex Romero (cliente 2) se deja libre para hacer la reserva en directo.
CREATE PROCEDURE sp_cargar_demo (IN p_fecha DATE)
BEGIN
    DECLARE v_fecha DATE DEFAULT COALESCE(p_fecha, CURDATE());
    DECLARE v_i INT DEFAULT 0;

    IF p_fecha IS NULL THEN
        WHILE v_i < 14 AND fn_motivo_jornada(1, v_fecha) IS NOT NULL DO
            SET v_fecha = DATE_ADD(v_fecha, INTERVAL 1 DAY), v_i = v_i + 1;
        END WHILE;
    END IF;

    INSERT INTO reserva (id_barberia, id_barbero, id_cliente, id_servicio, fecha, hora_inicio,
                         hora_fin, precio, estado, origen, observaciones, id_creador, fecha_creacion)
    SELECT 1, d.id_barbero, d.id_cliente, s.id_servicio, v_fecha, d.hora,
           ADDTIME(d.hora, SEC_TO_TIME(s.duracion_min * 60)), s.precio,
           IF(TIMESTAMP(v_fecha, ADDTIME(d.hora, SEC_TO_TIME(s.duracion_min * 60))) <= NOW(),
              'REALIZADA', 'CONFIRMADA'),
           d.origen, d.obs, d.id_creador, NOW()
      FROM (
            SELECT 1 AS id_barbero,  6 AS id_cliente, 1 AS id_servicio, CAST('10:00' AS TIME) AS hora, 'TELEFONO'   AS origen, NULL AS obs, 1 AS id_creador
  UNION ALL SELECT 1,  8, 3, '12:00', 'PRESENCIAL', 'Cliente sin cuenta, ha venido al local.', 1
  UNION ALL SELECT 1,  3, 2, '16:00', 'APP',        NULL, 3
  UNION ALL SELECT 2, 10, 4, '10:30', 'APP',        NULL, 10
  UNION ALL SELECT 2,  4, 3, '18:00', 'TELEFONO',   'Prefiere que le llamen si hay retraso.', 1
  UNION ALL SELECT 3,  9, 1, '16:30', 'APP',        NULL, 9
  UNION ALL SELECT 3,  5, 6, '18:30', 'PRESENCIAL', NULL, 1
           ) d
      JOIN servicio s ON s.id_servicio = d.id_servicio
     WHERE fn_motivo_jornada(d.id_barbero, v_fecha) IS NULL
       AND NOT EXISTS (SELECT 1 FROM reserva r
                        WHERE r.id_barbero = d.id_barbero AND r.fecha = v_fecha
                          AND r.estado <> 'CANCELADA'
                          AND r.hora_inicio < ADDTIME(d.hora, SEC_TO_TIME(s.duracion_min * 60))
                          AND r.hora_fin > d.hora)
       AND NOT EXISTS (SELECT 1 FROM reserva r
                        WHERE r.id_cliente = d.id_cliente AND r.fecha = v_fecha
                          AND r.estado <> 'CANCELADA'
                          AND r.hora_inicio < ADDTIME(d.hora, SEC_TO_TIME(s.duracion_min * 60))
                          AND r.hora_fin > d.hora)
       AND d.hora >= (SELECT GREATEST(hb.hora_inicio, h.hora_apertura)
                        FROM horario_barbero hb
                        JOIN horario_barberia h ON h.id_barberia = 1
                                               AND h.dia_semana = hb.dia_semana
                       WHERE hb.id_barbero = d.id_barbero
                         AND hb.dia_semana = WEEKDAY(v_fecha) + 1)
       AND ADDTIME(d.hora, SEC_TO_TIME(s.duracion_min * 60)) <=
           (SELECT LEAST(hb.hora_fin, h.hora_cierre)
              FROM horario_barbero hb
              JOIN horario_barberia h ON h.id_barberia = 1
                                     AND h.dia_semana = hb.dia_semana
             WHERE hb.id_barbero = d.id_barbero
               AND hb.dia_semana = WEEKDAY(v_fecha) + 1);

    UPDATE reserva
       SET codigo = CONCAT('BH-', LPAD(YEAR(fecha) MOD 100, 2, '0'), LPAD(MONTH(fecha), 2, '0'),
                           '-', LPAD(id_reserva, 4, '0'))
     WHERE codigo IS NULL;

    SELECT v_fecha AS dia_demo, ROW_COUNT() AS reservas_creadas;
END$$

DELIMITER ;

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

-- ---------------------------------------------------------------------
-- 4. RESERVAS DE DEMOSTRACIÓN PARA EL DÍA DE LA DEFENSA
--    Crea reservas para hoy (o el siguiente día abierto) con los tres barberos
--    activos. Para otro día:  CALL sp_cargar_demo('2027-01-20');
-- ---------------------------------------------------------------------
CALL sp_cargar_demo(NULL);

-- Fin del script
