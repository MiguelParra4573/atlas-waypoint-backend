-- Datos de prueba centrados en Quito, Ecuador: 100 vehiculos (PBA-0001 a PBA-0100) con su GPS,
-- 40 conductores con cedula valida, 10 rutas activas, 3 geocercas, 8 puntos de entrega y 20
-- entregas PENDING. Requiere las migraciones 014 y 015 (catalogo de tipos y dispositivos GPS).
-- Idempotente: lo que ya existe no se toca. No es una migracion.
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

-- Rutas: punto inicial y paso por punto (~600 m) a lo largo de cada eje
INSERT INTO route (name, active)
SELECT format('Quito Ruta %s', lpad(r::text, 2, '0')), true
FROM generate_series(1, 10) AS r
ON CONFLICT (name) DO NOTHING;

INSERT INTO route_point (route_id, seq, lat, lon)
SELECT ruta.id, s, e.lat0 + (s - 1) * e.dlat, e.lon0 + (s - 1) * e.dlon
FROM (VALUES
  (1, -0.2150, -78.5030, 0.0055,  0.0006),  -- Av. 10 de Agosto
  (2, -0.2250, -78.4960, 0.0055,  0.0003),  -- Av. Amazonas
  (3, -0.2400, -78.4650, 0.0055,  0.0005),  -- Av. Simon Bolivar
  (4, -0.2300, -78.5380, 0.0055,  0.0003),  -- Av. Mariscal Sucre
  (5, -0.1500, -78.5450, 0.0055, -0.0004),  -- Av. Occidental
  (6, -0.2000, -78.4880, 0.0055,  0.0008),  -- Av. 6 de Diciembre
  (7, -0.2900, -78.5200, 0.0040,  0.0040),  -- Av. Maldonado
  (8, -0.1800, -78.4830, 0.0050,  0.0022),  -- Av. Eloy Alfaro
  (9, -0.1800, -78.4800, 0.0055, -0.0003),  -- Av. Shyris
  (10,-0.1650, -78.5020, 0.0055,  0.0006)   -- Av. de la Prensa
) AS e (r, lat0, lon0, dlat, dlon)
JOIN route ruta ON ruta.name = format('Quito Ruta %s', lpad(e.r::text, 2, '0'))
CROSS JOIN generate_series(1, 9) AS s
WHERE NOT EXISTS (SELECT 1 FROM route_point p WHERE p.route_id = ruta.id);

-- Geocercas
INSERT INTO geofence (name, polygon, speed_limit_kmh, active, fleet_wide)
VALUES
 ('Quito Norte',
  '[{"lat":-0.200,"lon":-78.560},{"lat":-0.200,"lon":-78.430},{"lat":-0.050,"lon":-78.430},{"lat":-0.050,"lon":-78.560}]',
  50, true, false),
 ('Quito Sur',
  '[{"lat":-0.350,"lon":-78.560},{"lat":-0.350,"lon":-78.430},{"lat":-0.200,"lon":-78.430},{"lat":-0.200,"lon":-78.560}]',
  50, true, false),
 ('Centro Histórico',
  '[{"lat":-0.2150,"lon":-78.5180},{"lat":-0.2150,"lon":-78.5060},{"lat":-0.2250,"lon":-78.5060},{"lat":-0.2250,"lon":-78.5180}]',
  30, true, false)
ON CONFLICT (name) DO NOTHING;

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
  ('La Carolina',  -0.1826, -78.4847, 200),
  ('Cumbayá',      -0.2030, -78.4400, 150),
  ('Carcelén',     -0.0900, -78.4730, 150),
  ('Quitumbe',     -0.2940, -78.5430, 150),
  ('La Mariscal',  -0.2020, -78.4900, 120),
  ('El Inca',      -0.1470, -78.4800, 250)
) AS l (name, lat, lon, radius)
WHERE NOT EXISTS (SELECT 1 FROM location x WHERE x.name = l.name);

-- Entregas PENDING: origen y destino distintos, hoy y manana. Una entrega solo sale si su vehiculo
-- paso antes por el origen, asi que las asignadas salen de puntos que estan sobre una ruta y llevan
-- un vehiculo que la recorre (el simulador da al vehiculo n la ruta n % 10): Quicentro y El Inca,
-- ruta 9; La Carolina, ruta 6. El resto queda sin vehiculo, en la bandeja del despachador.
INSERT INTO delivery (vehicle_id, origin_location_id, destination_location_id,
                      planned_start, planned_end, status, cargo_kg)
SELECT (SELECT id FROM vehicle
         WHERE plate = 'PBA-' || lpad((CASE i % 8 WHEN 0 THEN 9 WHEN 2 THEN 6 WHEN 7 THEN 39 END
                                       + 10 * (i / 8))::text, 4, '0')),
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
