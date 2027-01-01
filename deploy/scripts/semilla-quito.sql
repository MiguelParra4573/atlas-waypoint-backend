-- Datos de prueba centrados en Quito, Ecuador: 100 vehiculos (PBA-0001 a PBA-0100) con su GPS,
-- 40 conductores con cedula valida, 30 rutas activas, 11 geocercas, 8 puntos de entrega y 20
-- entregas PENDING. Requiere las migraciones 014 y 015 (catalogo de tipos y dispositivos GPS), la 029
-- (proposito de las geocercas) y la 030 (semaforos de las rutas).
-- Idempotente: lo que ya existe no se toca. Una base sembrada con las rutas en linea recta de antes
-- se pasa a las nuevas con actualizar-mapa-quito.sql. No es una migracion.
--
-- Rutas y geocercas: (c) colaboradores de OpenStreetMap, ODbL 1.0. Salen de datos-mapa-quito.sql,
-- que tiene que estar en esta misma carpeta, con semaforos-quito.sql.
--
--   podman compose --env-file .env exec postgres psql -U waypoint -d waypoint -f /scripts/semilla-quito.sql

\set ON_ERROR_STOP on
SET client_min_messages = warning;

-- Tipo que usa la semilla y que el catalogo base (migracion 014) no trae
INSERT INTO vehicle_type (code, name, active) VALUES ('PICKUP', 'Camioneta', true)
ON CONFLICT (code) DO NOTHING;

-- Vehiculos
INSERT INTO vehicle (plate, type, capacity_kg, status)
SELECT format('PBA-%s', lpad(n::text, 4, '0')),
       (ARRAY['VAN','TRUCK','PICKUP','MOTORCYCLE'])[1 + n % 4],
       (ARRAY[1000,5000,700,50])[1 + n % 4],
       'IDLE'
FROM generate_series(1, 100) AS n
ON CONFLICT (plate) DO NOTHING;

-- Conductores
INSERT INTO driver (full_name, document)
SELECT (ARRAY['Carlos','Maria','Luis','Ana','Jorge','Patricia','Diego','Gabriela','Fernando','Paola'])[1 + n % 10]
       || ' ' ||
       (ARRAY['Andrade','Cevallos','Chiliquinga','Guamán','Játiva','Loachamín','Narváez','Quishpe','Tipán','Villacís'])[1 + (n / 4) % 10]
       || ' ' ||
       (ARRAY['Torres','Proaño','Males','Yánez'])[1 + n % 4],
       c.cedula
FROM generate_series(1, 40) AS n
CROSS JOIN LATERAL (
    -- Cedula de Pichincha (17), tercer digito menor que 6 y verificador modulo 10
    SELECT base || ((10 - (sum(CASE WHEN d * k > 9 THEN d * k - 9 ELSE d * k END) % 10)) % 10)::text AS cedula
    FROM (SELECT '17' || (n % 6)::text || lpad(((n * 7919) % 1000000)::text, 6, '0') AS base) b,
         LATERAL (SELECT substr(b.base, i, 1)::int AS d, CASE WHEN i % 2 = 1 THEN 2 ELSE 1 END AS k
                  FROM generate_series(1, 9) AS i) x
    GROUP BY base
) c
ON CONFLICT (document) DO NOTHING;

-- Dispositivos GPS: uno por vehiculo, IMEI de 15 digitos con verificador Luhn
INSERT INTO gps_device (imei, model, vehicle_id, active)
SELECT g.imei, 'Teltonika FMB920', v.id, true
FROM vehicle v
CROSS JOIN LATERAL (
    SELECT base || ((10 - (sum(CASE WHEN i % 2 = 0 THEN (CASE WHEN d * 2 > 9 THEN d * 2 - 9 ELSE d * 2 END) ELSE d END) % 10)) % 10)::text AS imei
    FROM (SELECT '35209810' || lpad(substr(v.plate, 5)::text, 6, '0') AS base) b,
         LATERAL (SELECT substr(b.base, i, 1)::int AS d, i FROM generate_series(1, 14) AS i) x
    GROUP BY base
) g
WHERE v.plate LIKE 'PBA-%'
ON CONFLICT DO NOTHING;

-- Rutas y geocercas calculadas sobre la red vial y los limites reales (deploy/datos-mapa)
\ir datos-mapa-quito.sql

INSERT INTO route (name, active)
SELECT name, true FROM mapa_ruta ORDER BY name
ON CONFLICT (name) DO NOTHING;

INSERT INTO route_point (route_id, seq, lat, lon)
SELECT ruta.id, p.seq, (p.punto ->> 0)::numeric, (p.punto ->> 1)::numeric
FROM mapa_ruta m
JOIN route ruta ON ruta.name = m.name
CROSS JOIN LATERAL jsonb_array_elements(m.points) WITH ORDINALITY AS p (punto, seq)
WHERE NOT EXISTS (SELECT 1 FROM route_point x WHERE x.route_id = ruta.id);

\ir semaforos-quito.sql

INSERT INTO geofence (name, polygon, speed_limit_kmh, active, fleet_wide, purpose)
SELECT name, polygon, speed_limit_kmh, true, false, purpose FROM mapa_zona ORDER BY name
ON CONFLICT (name) DO NOTHING;

-- PBA-0001 a 0030 recorren las rutas 01 a 10, que no salen de Quito Norte, y PBA-0031 a 0060 las
-- rutas 11 a 20, que no salen de Quito Sur: el simulador reparte tres vehiculos seguidos por ruta.
INSERT INTO vehicle_geofence (vehicle_id, geofence_id)
SELECT v.id, g.id
FROM vehicle v
JOIN geofence g ON g.name = CASE WHEN substr(v.plate, 5)::int <= 30 THEN 'Quito Norte' ELSE 'Quito Sur' END
WHERE v.plate LIKE 'PBA-%' AND substr(v.plate, 5)::int <= 60
ON CONFLICT DO NOTHING;

-- Puntos de entrega
INSERT INTO location (name, lat, lon, radius_m)
SELECT l.name, l.lat, l.lon, l.radius
FROM (VALUES
  ('Quicentro',    -0.1766, -78.4797, 150),
  ('El Recreo',    -0.2531, -78.5206, 150),
  ('La Carolina',  -0.1826, -78.4847, 250),  -- dentro del parque: la calle mas cercana, a 219 m
  ('Cumbayá',      -0.2030, -78.4400, 150),
  ('Carcelén',     -0.0900, -78.4730, 150),
  ('Quitumbe',     -0.2940, -78.5430, 150),
  ('La Mariscal',  -0.2020, -78.4900, 120),
  ('El Inca',      -0.1470, -78.4800, 250)
) AS l (name, lat, lon, radius)
WHERE NOT EXISTS (SELECT 1 FROM location x WHERE x.name = l.name);

-- Entregas PENDING: origen y destino distintos, hoy y manana. Una entrega solo sale si su vehiculo
-- paso antes por el origen, asi que las asignadas llevan un vehiculo cuya ruta pasa por el origen y
-- despues por el destino: Quicentro y Cumbaya, ruta 21 (PBA-0061 a 0063); La Carolina y Quitumbe,
-- ruta 22 (0064 a 0066); El Inca y La Carolina, ruta 03 (0007 a 0009). Las motos, que no admiten la
-- carga, no se usan. El resto queda sin vehiculo, en la bandeja del despachador.
INSERT INTO delivery (vehicle_id, origin_location_id, destination_location_id,
                      planned_start, planned_end, status, cargo_kg)
SELECT (SELECT id FROM vehicle
         WHERE plate = (CASE i % 8 WHEN 0 THEN ARRAY['PBA-0061', 'PBA-0062', 'PBA-0061']
                                   WHEN 2 THEN ARRAY['PBA-0064', 'PBA-0065', 'PBA-0066']
                                   WHEN 7 THEN ARRAY['PBA-0008', 'PBA-0009'] END)[1 + i / 8]),
       o.id, d.id,
       date_trunc('day', now()) + ((i / 10) * interval '1 day') + ((8 + i % 10) * interval '1 hour'),
       date_trunc('day', now()) + ((i / 10) * interval '1 day') + ((10 + i % 10) * interval '1 hour'),
       'PENDING',
       100 + i * 10
FROM generate_series(0, 19) AS i
JOIN location o ON o.name = (ARRAY['Quicentro','El Recreo','La Carolina','Cumbayá','Carcelén','Quitumbe','La Mariscal','El Inca'])[1 + i % 8]
JOIN location d ON d.name = (ARRAY['Quicentro','El Recreo','La Carolina','Cumbayá','Carcelén','Quitumbe','La Mariscal','El Inca'])[1 + (i + 3) % 8]
WHERE NOT EXISTS (SELECT 1 FROM delivery x
                   WHERE x.origin_location_id = o.id AND x.destination_location_id = d.id
                     AND x.cargo_kg = 100 + i * 10);

SELECT (SELECT count(*) FROM vehicle WHERE plate LIKE 'PBA-%') AS vehiculos,
       (SELECT count(*) FROM driver) AS conductores,
       (SELECT count(*) FROM route WHERE name LIKE 'Quito Ruta %') AS rutas,
       (SELECT count(*) FROM route_point) AS puntos_ruta,
       (SELECT count(*) FROM geofence) AS geocercas,
       (SELECT count(*) FROM vehicle_geofence) AS asignaciones_geo,
       (SELECT count(*) FROM location) AS puntos_entrega,
       (SELECT count(*) FROM delivery) AS entregas;
