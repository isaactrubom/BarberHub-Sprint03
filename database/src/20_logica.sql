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
