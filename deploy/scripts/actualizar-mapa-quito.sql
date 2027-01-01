-- Pasa a las rutas y formas nuevas una base que ya tiene las antiguas de semilla-quito.sql:
--   * reemplaza los puntos de «Quito Ruta 01» a «Quito Ruta 30» y crea las rutas que falten;
--   * carga los semaforos de esas rutas (semaforos-quito.sql, en esta misma carpeta);
--   * cambia la forma de las geocercas «Quito Norte», «Quito Sur» y «Centro Histórico», si existen;
--   * sube el radio de los puntos de entrega de la semilla que hoy sea menor que el de la semilla.
--     Nunca baja un radio, y un punto se reconoce por nombre y coordenadas: los demas no se tocan.
-- No toca ninguna otra geocerca, ni limites, asignaciones, reglas, posiciones, alertas o entregas.
-- AVISO: las entregas antiguas siguen con su vehiculo, aunque ahora recorra otra ruta que no pase
-- por el origen o el destino. No se reasignan solas: hay que revisarlas en la aplicacion.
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

-- Las rutas nuevas pasan mas lejos de algunos puntos: con el radio antiguo no se entra ni se sale.
UPDATE location l
SET radius_m = s.radius
FROM (VALUES
  ('Quicentro',    -0.1766, -78.4797, 150),
  ('El Recreo',    -0.2531, -78.5206, 150),
  ('La Carolina',  -0.1826, -78.4847, 250),
  ('Cumbayá',      -0.2030, -78.4400, 150),
  ('Carcelén',     -0.0900, -78.4730, 150),
  ('Quitumbe',     -0.2940, -78.5430, 150),
  ('La Mariscal',  -0.2020, -78.4900, 120),
  ('El Inca',      -0.1470, -78.4800, 250)
) AS s (name, lat, lon, radius)
WHERE l.name = s.name AND l.lat = s.lat AND l.lon = s.lon AND l.radius_m < s.radius;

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

\ir semaforos-quito.sql

COMMIT;

SELECT (SELECT count(*) FROM route r JOIN mapa_ruta m USING (name)) AS rutas,
       (SELECT count(*) FROM route_point p JOIN route r ON r.id = p.route_id
         JOIN mapa_ruta m USING (name)) AS puntos,
       (SELECT count(*) FROM geofence g JOIN mapa_zona z USING (name, polygon)
         WHERE z.name IN ('Quito Norte', 'Quito Sur', 'Centro Histórico')) AS zonas_actualizadas;
