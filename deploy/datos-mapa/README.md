# Datos de mapa de Quito

Rutas del simulador, geocercas de ejemplo y catálogo de lugares, calculados desde OpenStreetMap.
Ningún programa de aquí usa la red: la aplicación y la semilla leen archivos versionados.

| Archivo | Qué es |
| --- | --- |
| `definiciones.py` | Qué rutas y zonas se generan. Es lo que se edita para cambiarlas |
| `rutas.json` | 30 circuitos cerrados sobre calles reales, en su sentido |
| `semaforos.json` | A cuántos metros de la salida de cada ruta está cada semáforo (`highway=traffic_signals`) |
| `zonas.json` | 11 geocercas con contorno real y su propósito (`DELIVERY`, `SLOW_ZONE`, `RISK`, `DEPOT`, `OTHER`) |
| `lugares.csv.gz` | Lugares del Distrito Metropolitano y el cantón Rumiñahui, para el buscador del mapa |
| `../scripts/datos-mapa-quito.sql` | Las rutas, sus semáforos y las zonas para `semilla-quito.sql`, `actualizar-mapa-quito.sql`, `semaforos-quito.sql` y `zonas-de-ejemplo.sql` |

## Regenerar

Python 3.10 o posterior con `osmium` (`pip install osmium==4.4.0`) y el extracto
`ecuador-latest.osm.pbf` de [Geofabrik](https://download.geofabrik.de/south-america/ecuador.html).

```bash
python -I recortar.py ecuador.osm.pbf quito.osm.pbf   # 2 min; deja 19 MB
python -I generar.py quito.osm.pbf                    # 4 min; o solo una parte: zonas, rutas, semaforos, sql, lugares
python -I comprobar.py quito.osm.pbf                  # 30 s; termina en 1 si algo no cumple
```

Con el mismo extracto salen archivos idénticos. Con uno nuevo hay que cambiar la fecha de `FUENTE` en
`generar.py`, y puede que alguna calle de `definiciones.py` ya no se llame igual: el script dice cuál.

`comprobar.py` vuelve a leer las vías, sin usar el grafo del generador, y mide cada 5 metros: distancia
a la vía transitable más cercana (tope 25 m), que haya calzada en el sentido de la marcha, que el
circuito cierre, que no salga de su zona, que cada semáforo esté sobre su ruta, y que cada polígono pase la misma validación del backend.

El mismo `quito.osm.pbf` alimenta el motor de rutas OSRM: cómo prepararlo y servirlo está en
[`../README.md`](../README.md#motor-de-rutas-osrm-opcional).

## `lugares.csv.gz`

CSV en UTF-8 con cabecera: `name, kind, sector, lat, lon, min_lat, min_lon, max_lat, max_lon, rank`.

- `kind`: `NEIGHBORHOOD`, `STREET` (una fila por calle y parroquia), `INTERSECTION` («Naciones Unidas y
  Río Amazonas»; el orden de las dos calles es fijo, así que se busca por palabras y no por la frase),
  `POI` y `ADDRESS` (calle y número, solo donde OpenStreetMap los tiene).
- `sector`: la parroquia. `rank`: de 1 (lo primero que conviene mostrar) a 9.
- Se descartan teléfonos, correos, nombres de familias o de quien atiende, casas con nombre propio y
  tiendas sin marca. El filtro es por patrones: puede quedar algún nombre de persona en un negocio.
- El límite entre Tumbaco y Guangopolo no está dibujado en OpenStreetMap y se cierra con una recta: ahí
  el sector es aproximado.

## Zonas

«Quito Norte» y «Quito Sur» son la unión de 14 parroquias urbanas cada una; «Centro Histórico», su
parroquia. La zona de riesgo es **ficticia**: una franja de la Ruta Viva elegida por no tener barrios.
El propósito va en el SQL y lo usan `semilla-quito.sql` y `zonas-de-ejemplo.sql`. Las zonas se crean
sin vehículos asignados ni alcance global, así que no hacen saltar alertas hasta que alguien las
asigne o las elija en una regla.

## Licencia

Datos © colaboradores de OpenStreetMap, bajo la
[Open Database License (ODbL) 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Extracto de
Geofabrik del 2026-12-26 (datos hasta las 21:21 UTC). Los archivos de esta carpeta y
`datos-mapa-quito.sql` son una base de datos derivada y conservan esa licencia: quien los use tiene
que mostrar la atribución «© colaboradores de OpenStreetMap».
