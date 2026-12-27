-- Pasa a las rutas y formas nuevas una base que ya tiene las antiguas de semilla-quito.sql:
--   * reemplaza los puntos de «Quito Ruta 01» a «Quito Ruta 30» y crea las rutas que falten;
--   * cambia la forma de las geocercas «Quito Norte», «Quito Sur» y «Centro Histórico», si existen.
-- No toca ninguna otra geocerca, ni limites, asignaciones, reglas, posiciones, alertas o entregas.
-- Una sola transaccion: si algo falla, la base queda como estaba. Idempotente. No es una migracion.
--
--   podman compose --env-file .env exec postgres psql -U waypoint -d waypoint -f /scripts/actualizar-mapa-quito.sql
--
-- El simulador lee las rutas al arrancar: se corre con el parado, o se reinicia despues.
-- (c) colaboradores de OpenStreetMap, ODbL 1.0. Los datos salen de datos-mapa-quito.sql, que tiene
-- que estar en esta misma carpeta.

\set ON_ERROR_STOP on
SET client_min_messages = warning;

BEGIN;

\ir datos-mapa-quito.sql

INSERT INTO route (name, active)
SELECT name, true FROM mapa_ruta ORDER BY name
ON CONFLICT (name) DO NOTHING;

DELETE FROM route_point p
USING route r, mapa_ruta m
WHERE p.route_id = r.id AND r.name = m.name;

INSERT INTO route_point (route_id, seq, lat, lon)
SELECT r.id, p.seq, (p.punto ->> 0)::numeric, (p.punto ->> 1)::numeric
FROM mapa_ruta m
JOIN route r ON r.name = m.name
CROSS JOIN LATERAL jsonb_array_elements(m.points) WITH ORDINALITY AS p (punto, seq);

UPDATE geofence g
SET polygon = z.polygon
FROM mapa_zona z
WHERE g.name = z.name
  AND z.name IN ('Quito Norte', 'Quito Sur', 'Centro Histórico')
  AND g.polygon IS DISTINCT FROM z.polygon;

-- Si una ruta no quedo completa, cerrada y con todos sus puntos, no se guarda nada.
DO $$
DECLARE
    malas text;
BEGIN
    SELECT string_agg(m.name, ', ' ORDER BY m.name) INTO malas
    FROM mapa_ruta m
    LEFT JOIN LATERAL (
        SELECT count(*) AS puntos,
               (array_agg((p.lat, p.lon) ORDER BY p.seq))[1]
                   = (array_agg((p.lat, p.lon) ORDER BY p.seq DESC))[1] AS cerrada
        FROM route r JOIN route_point p ON p.route_id = r.id
        WHERE r.name = m.name
    ) q ON true
    WHERE q.puntos <> jsonb_array_length(m.points) OR q.cerrada IS NOT TRUE;
    IF malas IS NOT NULL THEN
        RAISE EXCEPTION 'Rutas mal cargadas: %', malas;
    END IF;
END $$;

COMMIT;

SELECT (SELECT count(*) FROM route r JOIN mapa_ruta m USING (name)) AS rutas,
       (SELECT count(*) FROM route_point p JOIN route r ON r.id = p.route_id
         JOIN mapa_ruta m USING (name)) AS puntos,
       (SELECT count(*) FROM geofence g JOIN mapa_zona z USING (name, polygon)
         WHERE z.name IN ('Quito Norte', 'Quito Sur', 'Centro Histórico')) AS zonas_actualizadas;
