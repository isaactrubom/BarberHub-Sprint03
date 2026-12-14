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
