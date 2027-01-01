"""Genera las rutas del simulador, sus semaforos, las geocercas y los lugares desde OpenStreetMap.

    python -I generar.py quito.osm.pbf [zonas|rutas|semaforos|sql|lugares ...]

Sin mas argumentos lo genera todo. Lee el recorte que deja recortar.py y no usa la red.
"""

import json
import sys
from collections import Counter
from pathlib import Path

AQUI = Path(__file__).resolve().parent
sys.path.insert(0, str(AQUI))  # -I no agrega la carpeta del script

import geometria as geo  # noqa: E402
from definiciones import PUNTOS, RUTAS, ZONAS  # noqa: E402

SQL = AQUI.parent / "scripts" / "datos-mapa-quito.sql"
FUENTE = "© colaboradores de OpenStreetMap, ODbL 1.0; extracto de Geofabrik del 2026-12-26"
TOLERANCIA_RUTA_M = 3
MARGEN_DE_ZONA_M = 60
MAX_VERTICES, MIN_VERTICES = 60, 8
# La ruta se simplifico con 3 m de tolerancia: un semaforo de su calzada queda a menos de estos metros.
SEMAFORO_A_LA_RUTA_M = 5
# Los de un mismo cruce, uno por calzada que se atraviesa, cuentan como uno.
MISMO_CRUCE_M = 45


def redondear(puntos):
    """Seis decimales, los de numeric(9,6): unos 11 cm. Sin puntos seguidos repetidos."""
    salida = []
    for lat, lon in puntos:
        p = (round(lat, 6), round(lon, 6))
        if not salida or p != salida[-1]:
            salida.append(p)
    return salida


# --- Zonas ---------------------------------------------------------------------------------------


def generar_zonas(archivo):
    from zonas import Contornos

    contornos = Contornos(archivo)
    zonas = []
    for nombre, proposito, limite, forma, origen in ZONAS:
        if forma[0] == "parroquias":
            anillo = contornos.union(forma[1], forma[2])
        elif forma[0] == "predio":
            anillo = contornos.predio(forma[1])
            if forma[2]:
                anillo = geo.ensanchar(geo.simplificar_anillo(anillo, 5), forma[2])
        elif forma[0] == "manzana":
            anillo = geo.ensanchar(contornos.manzana(forma[1], forma[2]), 15)
        else:
            linea = contornos.linea(forma[1], forma[2], forma[3])
            anillo = geo.corredor(geo.simplificar(linea, 15), 70)
        anillo = reducir(anillo, nombre)
        zonas.append(
            {
                "name": nombre,
                "purpose": proposito,
                "speedLimitKmh": limite,
                "source": origen,
                "polygon": [{"lat": lat, "lon": lon} for lat, lon in anillo],
            }
        )
        print(f"  {nombre}: {len(anillo)} vertices, {abs(geo.area_con_signo(anillo)) / 1e6:.2f} km2")
    escribir_json("zonas.json", {"attribution": FUENTE, "zones": zonas})


def reducir(anillo, nombre):
    """La forma mas fiel que cabe en 60 vertices y que el backend acepta."""
    tolerancia = 1.0
    while tolerancia < 500:
        corto = redondear(geo.simplificar_anillo(anillo, tolerancia))
        if len(corto) <= MAX_VERTICES and not geo.lados_que_se_cortan(corto):
            if len(corto) < MIN_VERTICES:
                raise ValueError(f"{nombre}: solo {len(corto)} vertices")
            return corto
        tolerancia *= 1.15
    raise ValueError(f"{nombre}: no hay forma valida")


# --- Rutas ---------------------------------------------------------------------------------------


def generar_rutas(archivo):
    from red import Red

    red = Red(archivo)
    zonas = {z["name"]: [(v["lat"], v["lon"]) for v in z["polygon"]] for z in leer("zonas.json")["zones"]}
    permitidos, nodos = {}, {}
    rutas, fallos = [], []
    for nombre, zona, descripcion, paradas in RUTAS:
        if zona not in permitidos:
            dentro = range(len(red.tramos)) if zona is None else tramos_dentro(red, zonas[zona])
            permitidos[zona] = red.conectados(set(dentro))
            nodos[zona] = nodos_por_calle(red, permitidos[zona])
        try:
            candidatos = [buscar_parada(red, permitidos[zona], nodos[zona], p) for p in paradas]
            circuito = cerrar(red, candidatos, permitidos[zona])
        except ValueError as fallo:
            fallos.append(f"{nombre}: {fallo}")
            continue
        puntos = [p for i in circuito for p in red.tramos[i].puntos[:-1]]
        puntos.append(puntos[0])
        cortos = redondear(geo.simplificar(puntos, TOLERANCIA_RUTA_M))
        pasa_por = [n for n, (lat, lon, radio) in PUNTOS.items() if a_la_ruta((lat, lon), puntos) <= radio]
        rutas.append(
            {
                "name": nombre,
                "description": descripcion,
                "zone": zona,
                "km": round(geo.largo(cortos) / 1000, 2),
                "locations": pasa_por,
                "points": cortos,
            }
        )
        print(f"  {nombre} · {descripcion}: {rutas[-1]['km']} km, {len(cortos)} puntos, pasa por {pasa_por}")
    if fallos:
        sys.exit("\n".join(fallos))
    escribir_json("rutas.json", {"attribution": FUENTE, "routes": rutas})


def a_la_ruta(punto, puntos):
    q, m = geo.plano(punto), [geo.plano(p) for p in puntos]
    return min(geo.al_segmento(q, a, b) for a, b in zip(m, m[1:]))


def tramos_dentro(red, zona):
    for i, tramo in enumerate(red.tramos):
        if all(geo.contiene(zona, p) and geo.al_borde(zona, p) > MARGEN_DE_ZONA_M for p in tramo.puntos):
            yield i


def nodos_por_calle(red, permitidos):
    calles = {}
    for i in permitidos:
        tramo = red.tramos[i]
        if tramo.nombre:
            calles.setdefault(tramo.nombre, set()).update((tramo.desde, tramo.hasta))
    return calles


def buscar_parada(red, permitidos, nodos, parada):
    """Los tramos por los que se puede dar por visitada una parada."""
    if isinstance(parada, str):
        lat, lon, radio = PUNTOS[parada]
        q = geo.plano((lat, lon))
        cerca = {}
        for i in permitidos:
            m = [geo.plano(p) for p in red.tramos[i].puntos]
            if abs(m[0][0] - q[0]) < 3000 and abs(m[0][1] - q[1]) < 3000:
                metros = min(geo.al_segmento(q, a, b) for a, b in zip(m, m[1:]))
                if metros < radio * 0.7:
                    cerca[i] = metros
        encontrados = set(cerca)
    else:
        por, altura = parada
        cruce = nodos.get(por, set()) & nodos.get(altura, set())
        encontrados = {
            i
            for i in permitidos
            if red.tramos[i].nombre == por and (red.tramos[i].desde in cruce or red.tramos[i].hasta in cruce)
        }
    if not encontrados:
        raise ValueError(f"no se encuentra la parada {parada}")
    return encontrados


def cerrar(red, paradas, permitidos):
    """El circuito mas rapido que pasa por las paradas en orden y vuelve al tramo del que salio."""
    mejor, menor = None, float("inf")
    for salida in sorted(paradas[0])[:12]:
        circuito, total, actual = [salida], 0, salida
        for metas in [*paradas[1:], {salida}]:
            if actual in metas and actual != salida:
                continue
            tramos, costo = red.camino(actual, metas, permitidos)
            if tramos is None:
                total = float("inf")
                break
            circuito += tramos
            total += costo
            actual = tramos[-1]
        if total < menor:
            mejor, menor = circuito[:-1], total
    if mejor is None:
        raise ValueError("no se puede cerrar el circuito")
    return mejor


# --- Semaforos -----------------------------------------------------------------------------------


def leer_semaforos(archivo):
    """Los nodos highway=traffic_signals, en metros (este, norte)."""
    import osmium

    lector = osmium.FileProcessor(archivo, osmium.osm.NODE).with_filter(
        osmium.filter.TagFilter(("highway", "traffic_signals"))
    )
    return [geo.plano((n.lat, n.lon)) for n in lector]


def generar_semaforos(archivo):
    nodos = leer_semaforos(archivo)
    rutas = []
    for ruta in leer("rutas.json")["routes"]:
        distancias = semaforos_de(ruta["points"], nodos)
        rutas.append({"name": ruta["name"], "distances": distancias})
        print(f"  {ruta['name']}: {len(distancias)} semaforos en {ruta['km']} km")
    escribir_json("semaforos.json", {"attribution": FUENTE, "routes": rutas})


def semaforos_de(puntos, nodos):
    """A cuantos metros de la salida esta cada semaforo de un circuito, en orden de marcha.

    Si el circuito pasa dos veces por el mismo cruce salen las dos. Se mide con haversine, como el
    simulador, para que los dos cuenten los mismos metros.
    """
    m = [geo.plano(p) for p in puntos]
    encontrados, recorrido = [], 0
    for i, (a, b) in enumerate(zip(m, m[1:])):
        largo = geo.distancia(puntos[i], puntos[i + 1])
        for q in nodos:
            if abs(q[0] - a[0]) > largo + 50 or abs(q[1] - a[1]) > largo + 50:
                continue
            if geo.al_segmento(q, a, b) <= SEMAFORO_A_LA_RUTA_M:
                encontrados.append(recorrido + largo * avance(q, a, b))
        recorrido += largo
    cruces, anterior = [], None
    for metros in sorted(encontrados):
        if anterior is None or metros - anterior > MISMO_CRUCE_M:
            cruces.append(round(metros, 1))
        anterior = metros
    # La salida y la llegada del circuito son el mismo lugar.
    if len(cruces) > 1 and cruces[0] + recorrido - cruces[-1] <= MISMO_CRUCE_M:
        cruces.pop()
    return cruces


def avance(p, a, b):
    """De 0 a 1, a que altura del segmento ab cae p."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    return max(0, min(1, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / (dx * dx + dy * dy)))


# --- Lugares --------------------------------------------------------------------------------------


def generar_lugares(archivo):
    import lugares

    filas = lugares.extraer(archivo)
    destino = AQUI / "lugares.csv.gz"
    sin_comprimir = lugares.escribir(filas, destino)
    for tipo, cuantos in sorted(Counter(f[1] for f in filas).items()):
        print(f"  {tipo}: {cuantos}")
    print(f"  {destino.name}: {len(filas)} filas, {destino.stat().st_size} bytes ({sin_comprimir} sin comprimir)")


# --- Salidas -------------------------------------------------------------------------------------


def leer(nombre):
    return json.loads((AQUI / nombre).read_text(encoding="utf-8"))


def escribir_json(nombre, datos):
    """Una ruta o una zona por linea: legible en un diff y sin ocupar de mas."""
    clave = next(k for k in datos if k != "attribution")
    filas = ",\n".join(
        json.dumps(fila, ensure_ascii=False, separators=(",", ":")) for fila in datos[clave]
    )
    texto = f'{{"attribution":{json.dumps(datos["attribution"], ensure_ascii=False)},"{clave}":[\n{filas}\n]}}\n'
    (AQUI / nombre).write_text(texto, encoding="utf-8", newline="\n")


def literal(texto):
    """Un literal de SQL: con standard_conforming_strings solo la comilla necesita escape."""
    return "'" + texto.replace("'", "''") + "'"


def texto_sql():
    rutas = [
        f"({literal(r['name'])}, {literal(json.dumps(r['points'], separators=(',', ':')))})"
        for r in leer("rutas.json")["routes"]
    ]
    zonas = [
        "({}, {}, {}, {})".format(
            literal(z["name"]),
            literal(z["purpose"]),
            "NULL" if z["speedLimitKmh"] is None else int(z["speedLimitKmh"]),
            literal(json.dumps(z["polygon"], separators=(",", ":"))),
        )
        for z in leer("zonas.json")["zones"]
    ]
    semaforos = [
        f"({literal(r['name'])}, {literal(json.dumps(r['distances'], separators=(',', ':')))})"
        for r in leer("semaforos.json")["routes"]
    ]
    return f"""-- GENERADO por deploy/datos-mapa/generar.py: no se edita a mano.
-- {FUENTE}.
-- Deja las rutas, sus semaforos y las zonas en tablas temporales de la sesion. Lo incluyen
-- semilla-quito.sql, actualizar-mapa-quito.sql, semaforos-quito.sql y zonas-de-ejemplo.sql, que
-- tienen que estar en esta misma carpeta.

DROP TABLE IF EXISTS pg_temp.mapa_ruta, pg_temp.mapa_zona, pg_temp.mapa_semaforo;
CREATE TEMP TABLE mapa_ruta (name varchar(100) PRIMARY KEY, points jsonb NOT NULL);
CREATE TEMP TABLE mapa_zona (
    name varchar(100) PRIMARY KEY,
    purpose varchar(20) NOT NULL,
    speed_limit_kmh int,
    polygon text NOT NULL
);
-- distances: metros desde la salida del circuito hasta cada semaforo
CREATE TEMP TABLE mapa_semaforo (name varchar(100) PRIMARY KEY, distances jsonb NOT NULL);

INSERT INTO mapa_ruta (name, points) VALUES
{(","+chr(10)).join(rutas)};

INSERT INTO mapa_zona (name, purpose, speed_limit_kmh, polygon) VALUES
{(","+chr(10)).join(zonas)};

INSERT INTO mapa_semaforo (name, distances) VALUES
{(","+chr(10)).join(semaforos)};
"""


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    sys.stdout.reconfigure(encoding="utf-8")
    archivo, partes = sys.argv[1], sys.argv[2:] or ["zonas", "rutas", "semaforos", "sql", "lugares"]
    if "zonas" in partes:
        generar_zonas(archivo)
    if "rutas" in partes:
        generar_rutas(archivo)
    if "semaforos" in partes:
        generar_semaforos(archivo)
    if "sql" in partes:
        SQL.write_text(texto_sql(), encoding="utf-8", newline="\n")
        print(f"  {SQL.name}: {SQL.stat().st_size} bytes")
    if "lugares" in partes:
        generar_lugares(archivo)


if __name__ == "__main__":
    main()
