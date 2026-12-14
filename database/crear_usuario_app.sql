-- Usuario de la API con los permisos mínimos (no usar root en la aplicación).
-- Ejecutar como root DESPUÉS de barberhub.sql o de la migración.
-- Cambia la contraseña y pásala a la API con la variable BH_DB_PASSWORD.
CREATE USER IF NOT EXISTS 'barberhub_app'@'localhost' IDENTIFIED BY 'CambiaEstaClave_2027';
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON barberhub.* TO 'barberhub_app'@'localhost';
FLUSH PRIVILEGES;
