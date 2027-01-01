-- Usuario de solo lectura del simulador (G-WPT-033, opcion a): SELECT sobre las
-- cuatro tablas que lee, vehicle, route, route_point y route_traffic_light, y nada mas. Idempotente: si
-- el usuario ya existe, solo le cambia la contrasena y repite los GRANT.
--
-- Se corre desde platform/, con el backend ya arrancado una vez para que Liquibase
-- haya creado las tablas. La contrasena va en la variable clave y tiene que ser la
-- misma que SIMULADOR_DB_PASSWORD del simulador:
--
--   podman compose --env-file .env exec postgres psql -U waypoint -d waypoint -v clave=... -f /scripts/usuario-simulador.sql

\set ON_ERROR_STOP on
SET client_min_messages = warning;

SELECT format('CREATE ROLE waypoint_simulador LOGIN PASSWORD %L', :'clave')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'waypoint_simulador') \gexec

SELECT format('ALTER ROLE waypoint_simulador LOGIN PASSWORD %L', :'clave') \gexec

ALTER ROLE waypoint_simulador SET default_transaction_read_only = on;
GRANT CONNECT ON DATABASE waypoint TO waypoint_simulador;
GRANT USAGE ON SCHEMA public TO waypoint_simulador;
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM waypoint_simulador;
GRANT SELECT ON vehicle, route, route_point, route_traffic_light TO waypoint_simulador;
