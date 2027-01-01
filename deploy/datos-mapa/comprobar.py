"""Comprueba rutas.json, semaforos.json, zonas.json y el SQL contra OpenStreetMap. Termina en 1 si algo no cumple.

    python -I comprobar.py quito.osm.pbf

No usa el grafo con el que se calcularon las rutas: vuelve a leer las vias y mide sobre ellas cada
5 metros de recorrido.
"""

import math
import sys
from collections import defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))  # -I no agrega la carpeta del script

import osmium  # noqa: E402

import generar  # noqa: E402
import geometria as geo  # noqa: E402

PASO_M = 5
MAXIMO_A_LA_VIA_M = 25
# Un tramo va en el sentido de la via si hay una calzada que lo permite, a menos de estos metros y
# con menos de este angulo. En una esquina recortada pueden fallar unos metros, nunca una cuadra.
CERCA_M, ANGULO = 6, 50
MAXIMO_SIN_SENTIDO_M = 20
CELDA_M = 60
ECUADOR = (-5.1, 1.5, -81.1, -75.1)  # continental: sur, norte, oeste, este
CLASES = {
    c + s for c in ("motorway", "trunk", "primary", "secondary", "tertiary") for s in ("", "_link")
} | {"unclassified", "residential"}
CERRADO = {"no", "private", "customers", "destination", "delivery", "permit"}


def leer_vias(archivo, cajas):
    """Segmentos transitables por celdas: (a, b, ida, vuelta) en metros."""
    celdas = defaultdict(list)
    lector = (
        osmium.FileProcessor(archivo, osmium.osm.NODE | osmium.osm.WAY)
        .with_locations("sparse_mem_array")
        .with_filter(osmium.filter.EntityFilter(osmium.osm.WAY))
        .with_filter(osmium.filter.KeyFilter("highway"))
    )
    for via in lector:
        t = via.tags
        acceso = t.get("motorcar") or t.get("motor_vehicle") or t.get("vehicle") or t.get("access")
        if t["highway"] not in CLASES or acceso in CERRADO:
            continue
        sentido = t.get("oneway", "")
        if sentido not in ("no", "yes", "-1") and (
            t.get("junction") in ("roundabout", "circular") or t["highway"] == "motorway"
        ):
            sentido = "yes"
        ida, vuelta = sentido != "-1", sentido not in ("yes", "true", "1")
        m = [geo.plano((n.lat, n.lon)) for n in via.nodes if n.location.valid()]
        for a, b in zip(m, m[1:]):
            for celda in celdas_de(a, b):
                if celda in cajas:
                    celdas[celda].append((a, b, ida, vuelta))
    return celdas


def celdas_de(a, b):
    """Las celdas del rectangulo del segmento, con una de margen."""
    xs = range(int(min(a[0], b[0]) // CELDA_M) - 1, int(max(a[0], b[0]) // CELDA_M) + 2)
    ys = range(int(min(a[1], b[1]) // CELDA_M) - 1, int(max(a[1], b[1]) // CELDA_M) + 2)
    return [(x, y) for x in xs for y in ys]


def muestras(puntos):
    """Un punto cada PASO_M metros de cada tramo, con el rumbo del tramo."""
    m = [geo.plano(p) for p in puntos]
    for a, b in zip(m, m[1:]):
        n = max(1, math.ceil(math.dist(a, b) / PASO_M))
        rumbo = math.degrees(math.atan2(b[0] - a[0], b[1] - a[1]))
        for k in range(n):
            f = (k + 0.5) / n
            yield (a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f), rumbo, math.dist(a, b) / n


def celda(p):
    return int(p[0] // CELDA_M), int(p[1] // CELDA_M)


def percentil(valores, p):
    return sorted(valores)[min(len(valores) - 1, int(len(valores) * p))]


def comprobar_ruta(ruta, celdas, zonas):
    puntos = [tuple(p) for p in ruta["points"]]
    fallos, distancias = [], []
    if puntos[0] != puntos[-1]:
        fallos.append("no cierra")
    if any(a == b for a, b in zip(puntos, puntos[1:])):
        fallos.append("puntos seguidos repetidos")
    racha = peor_racha = sin_sentido = largo = 0
    for p, rumbo, metros in muestras(puntos):
        cerca = alineada = MAXIMO_A_LA_VIA_M * 10
        for a, b, ida, vuelta in celdas.get(celda(p), ()):
            d = geo.al_segmento(p, a, b)
            cerca = min(cerca, d)
            via = math.degrees(math.atan2(b[0] - a[0], b[1] - a[1]))
            if (ida and geo.giro(via, rumbo) < ANGULO) or (vuelta and geo.giro(via + 180, rumbo) < ANGULO):
                alineada = min(alineada, d)
        distancias.append(cerca)
        largo += metros
        racha = 0 if alineada <= CERCA_M else racha + metros
        sin_sentido += 0 if alineada <= CERCA_M else metros
        peor_racha = max(peor_racha, racha)
    if max(distancias) > MAXIMO_A_LA_VIA_M:
        fallos.append(f"se aleja {max(distancias):.1f} m de una via")
    if peor_racha > MAXIMO_SIN_SENTIDO_M:
        fallos.append(f"{peor_racha:.0f} m seguidos contra el sentido")
    margen = None
    if ruta["zone"]:
        zona = zonas[ruta["zone"]]
        en_grados = [geo.geografico(*p) for p, _, _ in muestras(puntos)]
        if not all(geo.contiene(zona, p) for p in en_grados):
            fallos.append(f"sale de {ruta['zone']}")
        margen = min(geo.al_borde(zona, p) for p in puntos)
    print(
        f"{ruta['name']}  {largo / 1000:6.2f} km  {len(puntos):4d} puntos  a la via: max "
        f"{max(distancias):5.2f} m, p95 {percentil(distancias, 0.95):4.2f} m  sin sentido "
        f"{sin_sentido:4.0f} m (seguidos {peor_racha:3.0f})  "
        + (f"margen en {ruta['zone']} {margen:.0f} m" if margen is not None else "")
    )
    return fallos, distancias, largo, sin_sentido


def comprobar_zona(zona):
    anillo = [(v["lat"], v["lon"]) for v in zona["polygon"]]
    fallos = []
    if not generar.MIN_VERTICES <= len(anillo) <= generar.MAX_VERTICES:
        fallos.append(f"{len(anillo)} vertices")
    if len(set(anillo)) != len(anillo):
        fallos.append("vertices repetidos")
    if geo.lados_que_se_cortan(anillo):
        fallos.append(f"se cortan los lados {geo.lados_que_se_cortan(anillo)}")
    sur, norte, oeste, este = ECUADOR
    if not all(sur <= lat <= norte and oeste <= lon <= este for lat, lon in anillo):
        fallos.append("fuera de Ecuador")
    if zona["speedLimitKmh"] is not None and not 5 <= zona["speedLimitKmh"] <= 200:
        fallos.append("limite de velocidad que el backend no acepta")
    print(
        f"{zona['name']}: {zona['purpose']}, {len(anillo)} vertices, "
        f"{abs(geo.area_con_signo(anillo)) / 1e6:.2f} km2"
    )
    return fallos


def comprobar_semaforos(ruta, distancias, nodos):
    """Vuelve a ubicar cada semaforo a sus metros de la salida y mide hasta el nodo mas cercano."""
    fallos = []
    largo = geo.largo(ruta["points"])
    if distancias != sorted(set(distancias)) or not all(0 <= d < largo for d in distancias):
        fallos.append("semaforos fuera de la ruta o desordenados")
    peor = 0
    for metros in distancias:
        lugar = geo.plano(punto_a(ruta["points"], metros))
        cerca = min(math.dist(lugar, n) for n in nodos)
        peor = max(peor, cerca)
        if cerca > generar.SEMAFORO_A_LA_RUTA_M + 1:
            fallos.append(f"el semaforo del metro {metros} esta a {cerca:.1f} m del mas cercano")
    return fallos, peor


def punto_a(puntos, metros):
    for a, b in zip(puntos, puntos[1:]):
        tramo = geo.distancia(a, b)
        if metros <= tramo:
            f = metros / tramo
            return a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f
        metros -= tramo
    return puntos[-1]


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    sys.stdout.reconfigure(encoding="utf-8")
    rutas = generar.leer("rutas.json")["routes"]
    zonas = generar.leer("zonas.json")["zones"]
    formas = {z["name"]: [(v["lat"], v["lon"]) for v in z["polygon"]] for z in zonas}
    fallos = [f"{z['name']}: {f}" for z in zonas for f in comprobar_zona(z)]
    cajas = {celda(p) for r in rutas for p, _, _ in muestras(r["points"])}
    celdas = leer_vias(sys.argv[1], cajas)
    todas, metros, contra = [], 0, 0
    for ruta in rutas:
        malos, distancias, largo, sin_sentido = comprobar_ruta(ruta, celdas, formas)
        fallos += [f"{ruta['name']}: {f}" for f in malos]
        todas += distancias
        metros += largo
        contra += sin_sentido
    semaforos = {r["name"]: r["distances"] for r in generar.leer("semaforos.json")["routes"]}
    nodos = generar.leer_semaforos(sys.argv[1])
    lejos = 0
    for ruta in rutas:
        malos, peor = comprobar_semaforos(ruta, semaforos.get(ruta["name"], []), nodos)
        fallos += [f"{ruta['name']}: {f}" for f in malos]
        lejos = max(lejos, peor)
    if semaforos.keys() != {r["name"] for r in rutas}:
        fallos.append("semaforos.json no tiene las mismas rutas que rutas.json")
    if generar.SQL.read_text(encoding="utf-8") != generar.texto_sql():
        fallos.append(f"{generar.SQL.name} no corresponde a los JSON: correr generar.py ... sql")
    print(
        f"\n{len(rutas)} rutas, {metros / 1000:.1f} km, {len(todas)} muestras. A la via mas cercana: "
        f"max {max(todas):.2f} m, p95 {percentil(todas, 0.95):.2f} m, media "
        f"{sum(todas) / len(todas):.2f} m. Sin calzada en su sentido: {contra:.0f} m "
        f"({contra / metros:.2%})"
    )
    print(f"{sum(map(len, semaforos.values()))} semaforos, a {lejos:.1f} m del nodo como mucho.")
    print("\n".join(["FALLA:", *fallos]) if fallos else "Todo cumple.")
    sys.exit(1 if fallos else 0)


if __name__ == "__main__":
    main()
