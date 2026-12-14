-- =====================================================================
--  BarberHub · Migración Sprint 02 -> Sprint 03 (varios barberos)
--  Proyecto Intermodular DAM · Grupo 2DAM-G02 · MariaDB 10.11 (probado)
--
--  Ejecución sobre una BD "barberhub" creada con el script del Sprint 02:
--      mariadb -u root -p < migracion_sprint02_a_sprint03.sql
--
--  Qué hace (sin borrar nada):
--    1. Comprueba que la migración no se ha aplicado ya.
--    2. Crea las tablas barbero, horario_barbero, ausencia_barbero y dia_especial.
--    3. Da de alta los barberos ficticios y sus jornadas. Si hubiera otras
--       barberías sin barberos, les crea un "Barbero principal" con el mismo
--       horario que la barbería.
--    4. Añade reserva.id_barbero y asigna cada reserva existente al primer
--       barbero de su barbería (Carlos Navarro en Navaja Studio). Supuesto: en el
--       Sprint 02 había una sola agenda sin solapes, así que todas siguen siendo
--       válidas en un único barbero, que trabaja todo el horario de apertura.
--    5. Cambia la restricción de franja única de barbería a barbero.
--    6. Sustituye la vista y los procedimientos por la versión multi-barbero y
--       añade los triggers anti-solape.
--    7. Muestra unas comprobaciones finales.
--  Conserva clientes, servicios, reservas, códigos y relaciones.
--  Hacer copia antes:  mariadb-dump -u root -p barberhub > backup_sprint02.sql
--  ARCHIVO GENERADO por build_sql.py a partir de database/src. No editar a mano.
-- =====================================================================

SET NAMES utf8mb4;
USE barberhub;

DROP PROCEDURE IF EXISTS tmp_comprobar_migracion;
DELIMITER $$
CREATE PROCEDURE tmp_comprobar_migracion()
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables
                WHERE table_schema = DATABASE() AND table_name = 'barbero') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'MIGRACION_YA_APLICADA: la tabla barbero ya existe';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.tables
                    WHERE table_schema = DATABASE() AND table_name = 'reserva') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'BD_NO_ENCONTRADA: no existe la BD del Sprint 02';
    END IF;
END$$
DELIMITER ;
CALL tmp_comprobar_migracion();
DROP PROCEDURE tmp_comprobar_migracion;

-- ---------------------------------------------------------------------
-- 1. TABLAS NUEVAS (misma definición que en barberhub.sql)
-- ---------------------------------------------------------------------
