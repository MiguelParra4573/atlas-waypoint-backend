-- En una base que ya existe:
--   * crea las zonas de ejemplo de deploy/datos-mapa que falten (por nombre), sin vehiculos
--     asignados y sin alcance global, asi que no hacen saltar ninguna alerta;
--   * pone el proposito de «Quito Norte», «Quito Sur» y «Centro Histórico», si existen y siguen en
--     OTHER.
-- No toca ninguna otra geocerca, ni formas, limites, asignaciones ni reglas. Una sola transaccion e
-- idempotente. Requiere la migracion 029. No es una migracion.
--
--   podman compose --env-file .env exec postgres psql -U waypoint -d waypoint -f /scripts/zonas-de-ejemplo.sql
--
-- (c) colaboradores de OpenStreetMap, ODbL 1.0. Los datos salen de datos-mapa-quito.sql, que tiene
-- que estar en esta misma carpeta.

\set ON_ERROR_STOP on
SET client_min_messages = warning;

BEGIN;

\ir datos-mapa-quito.sql

INSERT INTO geofence (name, polygon, speed_limit_kmh, active, fleet_wide, purpose)
SELECT name, polygon, speed_limit_kmh, true, false, purpose
FROM mapa_zona
WHERE name NOT IN ('Quito Norte', 'Quito Sur', 'Centro Histórico')
ORDER BY name
ON CONFLICT (name) DO NOTHING;

UPDATE geofence g
SET purpose = z.purpose
FROM mapa_zona z
WHERE g.name = z.name
  AND z.name IN ('Quito Norte', 'Quito Sur', 'Centro Histórico')
  AND g.purpose = 'OTHER';

COMMIT;

SELECT g.name, g.purpose, g.active, g.fleet_wide,
       (SELECT count(*) FROM vehicle_geofence vg WHERE vg.geofence_id = g.id) AS vehiculos
FROM geofence g
JOIN mapa_zona z USING (name)
ORDER BY g.name;
