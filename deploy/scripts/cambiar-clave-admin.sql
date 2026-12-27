-- Pone o cambia la contrasena de un usuario (G-WPT-052). Pensado para el ADMIN
-- que crea el changeSet 008 en una base vacia, admin@waypoint.local, que nace sin
-- contrasena utilizable; sirve igual para cualquier otro usuario.
--
-- Se corre desde platform/, con Postgres levantado y el backend ya arrancado una
-- vez, para que Liquibase haya creado las tablas:
--
--   podman compose --env-file .env exec postgres psql -U waypoint -d waypoint -f /scripts/cambiar-clave-admin.sql
--
-- Pide el correo y la contrasena. Ojo: psql muestra la contrasena mientras la
-- escribes. No queda guardada en ningun archivo: el hash BCrypt lo calcula
-- Postgres con pgcrypto, y el backend lo acepta igual que uno propio.

\set ON_ERROR_STOP on
\set QUIET on
SET client_min_messages = warning;

\prompt 'Correo [admin@waypoint.local]: ' correo
\prompt 'Contrasena nueva (12 a 72 caracteres): ' clave

SELECT coalesce(nullif(lower(trim(:'correo')), ''), 'admin@waypoint.local') AS correo \gset
SELECT length(:'clave') BETWEEN 12 AND 72 AS clave_valida \gset

\if :clave_valida
    CREATE EXTENSION IF NOT EXISTS pgcrypto;
    UPDATE app_user
       SET password_hash = crypt(:'clave', gen_salt('bf', 10)),
           temporary_password_expires_at = NULL,
           updated_at = now()
     WHERE email = :'correo'
    RETURNING email AS actualizado, role, active;
    SELECT count(*) = 0 AS no_existe FROM app_user WHERE email = :'correo' \gset
    \if :no_existe
        \echo 'No existe ningun usuario con ese correo: no se cambio nada.'
    \else
        \echo 'Listo. Entra con POST /auth/login.'
    \endif
\else
    \echo 'La contrasena debe tener de 12 a 72 caracteres: no se cambio nada.'
\endif

\unset clave
