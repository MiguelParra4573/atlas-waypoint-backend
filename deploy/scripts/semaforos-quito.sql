-- Carga en route_traffic_light los semaforos reales de «Quito Ruta 01» a «Quito Ruta 30»: a cuantos
-- metros de la salida de cada circuito esta cada uno. Con ellos el simulador frena en los cruces.
-- Requiere la migracion 030. Lo incluyen semilla-quito.sql y actualizar-mapa-quito.sql; suelto sirve
-- para una base que ya tiene las rutas nuevas. Idempotente. No es una migracion.
--
--   podman compose --env-file .env exec postgres psql -U waypoint -d waypoint -f /scripts/semaforos-quito.sql
--
-- Solo toca las rutas cuyos puntos son los del mapa: en otras, los metros no corresponderian.
-- El simulador los lee al arrancar. (c) colaboradores de OpenStreetMap, ODbL 1.0. Los datos salen de
-- datos-mapa-quito.sql, que tiene que estar en esta misma carpeta.

\set ON_ERROR_STOP on
SET client_min_messages = warning;

\ir datos-mapa-quito.sql

DROP TABLE IF EXISTS pg_temp.semaforo_nuevo, pg_temp.ruta_del_mapa;
CREATE TEMP TABLE ruta_del_mapa AS
SELECT r.id, m.name
FROM mapa_ruta m
JOIN route r ON r.name = m.name
WHERE m.points = (
    SELECT jsonb_agg(jsonb_build_array(p.lat, p.lon) ORDER BY p.seq)
    FROM route_point p WHERE p.route_id = r.id);

CREATE TEMP TABLE semaforo_nuevo AS
SELECT r.id AS route_id, d.metros::numeric(8,1) AS distance_m
FROM ruta_del_mapa r
JOIN mapa_semaforo s ON s.name = r.name
CROSS JOIN LATERAL jsonb_array_elements_text(s.distances) AS d (metros);

-- Primero lo que falta y despues lo que sobra: el simulador nunca ve una ruta sin semaforos.
INSERT INTO route_traffic_light (route_id, distance_m)
SELECT route_id, distance_m FROM semaforo_nuevo
ON CONFLICT (route_id, distance_m) DO NOTHING;

DELETE FROM route_traffic_light t
USING ruta_del_mapa r
WHERE t.route_id = r.id
  AND NOT EXISTS (SELECT 1 FROM semaforo_nuevo n
                  WHERE n.route_id = t.route_id AND n.distance_m = t.distance_m);

SELECT count(DISTINCT route_id) AS rutas_con_semaforos, count(*) AS semaforos
FROM route_traffic_light;
