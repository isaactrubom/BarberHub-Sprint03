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
