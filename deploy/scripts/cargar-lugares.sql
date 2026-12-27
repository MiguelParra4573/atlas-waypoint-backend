-- Carga (o reemplaza) el catalogo de lugares del buscador del mapa, desde
-- deploy/datos-mapa/lugares.csv.gz. Requiere la migracion 028. No es una migracion.
--
-- Una sola transaccion: quien busque mientras corre sigue viendo el catalogo anterior, y si algo
-- falla la tabla queda como estaba. Repetible: cada carga reemplaza todo. Tarda unos segundos.
--
-- El psql lee lugares.csv.gz de la carpeta `dir` (por defecto /tmp) dentro del contenedor, asi que
-- primero se copia alli. Desde la carpeta deploy/ de este repo:
--
--   Produccion:
--     docker compose -f compose.prod.yaml cp datos-mapa/lugares.csv.gz postgres:/tmp/lugares.csv.gz
--     docker compose -f compose.prod.yaml exec postgres psql -U waypoint -d waypoint -f /scripts/cargar-lugares.sql
--
--   Local (platform/, con Podman):
--     podman cp datos-mapa/lugares.csv.gz atlas-waypoint-postgres-1:/tmp/lugares.csv.gz
--     podman cp scripts/cargar-lugares.sql atlas-waypoint-postgres-1:/tmp/cargar-lugares.sql
--     podman exec atlas-waypoint-postgres-1 psql -U waypoint -d waypoint -f /tmp/cargar-lugares.sql
--
-- Si el archivo esta en otra carpeta del contenedor: psql ... -v dir=/scripts -f ...
--
-- Lugares: (c) colaboradores de OpenStreetMap, ODbL 1.0.

\set ON_ERROR_STOP on
SET client_min_messages = warning;

\if :{?dir}
\else
    \set dir /tmp
\endif
\cd :dir

BEGIN;

CREATE TEMP TABLE place_carga (
    name text, kind text, sector text,
    lat double precision, lon double precision,
    min_lat double precision, min_lon double precision,
    max_lat double precision, max_lon double precision,
    rank smallint
) ON COMMIT DROP;

-- HEADER MATCH falla si las columnas del archivo cambian de nombre o de orden.
\copy place_carga from program 'gzip -dc lugares.csv.gz' with (format csv, header match, encoding 'UTF8')

DO $$
BEGIN
    IF (SELECT count(*) FROM place_carga) < 1000 THEN
        RAISE EXCEPTION 'El archivo de lugares llego vacio o incompleto: no se cambia nada';
    END IF;
END $$;

-- Dos cargas a la vez se ponen en fila; las lecturas siguen.
LOCK TABLE place IN EXCLUSIVE MODE;

DELETE FROM place;

INSERT INTO place (name, kind, sector, lat, lon, min_lat, min_lon, max_lat, max_lon, rank)
SELECT name, kind, sector, lat, lon, min_lat, min_lon, max_lat, max_lon, rank
FROM place_carga;

COMMIT;

-- Fuera de la transaccion: limpia lo que dejo la carga anterior y actualiza las estadisticas.
VACUUM (ANALYZE) place;

SELECT kind, count(*) AS lugares FROM place GROUP BY kind ORDER BY kind;
