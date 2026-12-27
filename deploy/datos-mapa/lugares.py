"""El catalogo de lugares que se pueden buscar: barrios, calles, cruces, sitios y direcciones."""

import csv
import gzip
import io
import math
import re
import unicodedata
from collections import Counter, defaultdict

import osmium

import geometria as geo
from zonas import mayor_anillo

COLUMNAS = "name kind sector lat lon min_lat min_lon max_lat max_lon rank".split()
# Las del canton Quito (urbanas, nivel 9, y rurales, nivel 8) y las del valle de los Chillos.
CANTONES = ("Quito", "Sangolqui")
# Nombres de parroquia que en OpenStreetMap estan sin tilde o con un agregado.
ESCRITURA = {
    "Alangasi": "Alangasí", "Atahualpa (Babaspamba)": "Atahualpa", "Calacali": "Calacalí",
    "Calderon": "Calderón", "Checa - Chilpa": "Checa", "Comite del Pueblo": "Comité del Pueblo",
    "Cumbaya": "Cumbayá", "Itchimbia": "Itchimbía", "Nayon": "Nayón", "Pintag": "Píntag",
    "Puellaro": "Puéllaro", "San Antonio": "San Antonio de Pichincha",
    "San Jose de Minas": "San José de Minas", "Yaruqui": "Yaruquí", "Zambiza": "Zámbiza",
}  # fmt: skip
LARGO_MAXIMO = 120
CELDA = 0.002  # grados, unos 220 m

# rank: 1 es lo que mas conviene mostrar primero y 9 lo que menos.
BARRIOS = {
    "town": 1, "suburb": 1, "village": 2, "quarter": 2, "neighbourhood": 2, "hamlet": 4, "locality": 5,
}  # fmt: skip
VIAS = {
    "motorway": 2, "trunk": 2, "primary": 2, "secondary": 3, "tertiary": 4, "unclassified": 6,
    "residential": 6, "living_street": 7, "pedestrian": 6, "service": 8, "track": 8,
}  # fmt: skip
SITIOS = {
    ("shop", "mall"): 1,
    ("aeroway", "aerodrome"): 1,
    ("amenity", "hospital"): 1,
    ("amenity", "university"): 1,
    ("amenity", "bus_station"): 1,
    ("amenity", "marketplace"): 2,
    ("leisure", "stadium"): 2,
    ("leisure", "park"): 3,
    ("tourism", "museum"): 3,
    ("tourism", "attraction"): 3,
    ("amenity", "college"): 3,
    ("amenity", "townhall"): 3,
    ("amenity", "school"): 4,
    ("amenity", "clinic"): 4,
    ("amenity", "courthouse"): 4,
    ("amenity", "fire_station"): 4,
    ("amenity", "police"): 5,
    ("amenity", "theatre"): 4,
    ("amenity", "library"): 4,
    ("leisure", "sports_centre"): 5,
    ("shop", "supermarket"): 4,
    ("shop", "department_store"): 4,
    ("shop", "wholesale"): 4,
    ("landuse", "industrial"): 5,
    ("landuse", "cemetery"): 5,
    ("amenity", "fuel"): 5,
    ("amenity", "place_of_worship"): 5,
    ("tourism", "hotel"): 5,
}
# Datos de personas que en OpenStreetMap estan metidos en un nombre: quien atiende o quien vive ahi,
# y telefonos o correos escritos donde iba el numero de casa.
PERSONA = re.compile(
    r"^(dr|dra|doctor|doctora|abg|ab|ing|lic|lcda|lcdo|od|psic|fam)\b"
    r"|\b(sr|sra|srta)\b|\bconsultorio|(?<!sagrada )(?<!la )\bfamilia\s+\w"
    r"|^casa de (?!la|el|los|retiro|oraci|espirit|teatro|campo|tablas|sucre)",
    re.I,
)
CONTACTO = re.compile(r"\d{7}|@|https?:|www\.", re.I)
TIPO_DE_VIA = re.compile(r"^(avenida|avda|av|calle|pasaje|psje)\b\.?\s+(?!\S{1,2}$)", re.I)
SIN_NOMBRE = re.compile(
    r"^(s/?n|sin nombre|n/a|\?+|(calle|pasaje|avenida)( s/?n)?|conjunto|residencia|barrio|parque)$", re.I
)
# Un subcentro de salud o una facultad no van delante del hospital o de la universidad.
MENOR = re.compile(r"^(sub ?centro|centro de salud|centro m[eé]dico|facultad|carrera|pre)\b", re.I)
RESIDENCIAL_MINIMO_M = 100  # menos es una casa con nombre, no un conjunto ni un barrio


class Sitio:
    """Puntos que se van juntando en una fila."""

    __slots__ = ("nombre", "rango", "puntos")

    def __init__(self, nombre, rango):
        self.nombre, self.rango, self.puntos = nombre, rango, []


def limpio(texto):
    """Sin caracteres de control ni espacios de mas; None si no sirve como nombre."""
    if not texto:
        return None
    texto = unicodedata.normalize("NFC", texto)
    texto = "".join(c if unicodedata.category(c)[0] != "C" else " " for c in texto)
    texto = " ".join(texto.split()).strip(" ,;.-")
    if len(texto) < 2 or len(texto) > LARGO_MAXIMO or SIN_NOMBRE.match(texto):
        return None
    if CONTACTO.search(re.sub(r"[\s().+-]", "", texto)) or PERSONA.search(texto):
        return None
    return texto


def clave(texto):
    """Para comparar nombres sin tildes, mayusculas ni el tipo de via."""
    texto = unicodedata.normalize("NFD", TIPO_DE_VIA.sub("", texto).lower())
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in texto if not unicodedata.combining(c))).strip()


class Sectores:
    """En que parroquia cae un punto. Las urbanas mandan sobre las rurales."""

    def __init__(self, limites, lineas):
        self.cantones, self.parroquias = [], []
        for nivel, nombre, partes in limites:
            if not all(p in lineas for p in partes):
                continue
            if (nivel == "6" and nombre in CANTONES) or nivel in ("8", "9"):
                lados = {
                    (min(a, b), max(a, b))
                    for parte in partes
                    for a, b in zip(lineas[parte], lineas[parte][1:])
                    if a != b
                }
                # Tumbaco y Guangopolo no tienen dibujado el limite entre las dos: se cierra en recta.
                puntas = Counter(p for parte in partes for p in (lineas[parte][0], lineas[parte][-1]))
                sueltas = sorted(p for p, veces in puntas.items() if veces % 2)
                if len(sueltas) == 2:
                    lados.add((sueltas[0], sueltas[1]))
                try:
                    anillo = mayor_anillo(lados)
                except ValueError as fallo:
                    print(f"  se omite el limite de {nombre} (nivel {nivel}): {fallo}")
                    continue
                anillo = geo.simplificar_anillo(anillo, 5)
                lats, lons = [p[0] for p in anillo], [p[1] for p in anillo]
                fila = (nivel, ESCRITURA.get(nombre, nombre), anillo, (min(lats), max(lats), min(lons), max(lons)))
                (self.cantones if nivel == "6" else self.parroquias).append(fila)
        self.parroquias.sort(key=lambda fila: fila[0], reverse=True)
        self.recordados = {}
        # Las celdas por las que pasa algun limite: en las demas, toda la celda es del mismo sector.
        self.partidas = set()
        for _, _, anillo, _ in self.cantones + self.parroquias:
            for a, b in zip(anillo, anillo[1:] + anillo[:1]):
                (x1, y1), (x2, y2) = self._celda(a), self._celda(b)
                for x in range(min(x1, x2), max(x1, x2) + 1):
                    self.partidas.update((x, y) for y in range(min(y1, y2), max(y1, y2) + 1))

    @staticmethod
    def _celda(p):
        return math.floor(p[0] / CELDA), math.floor(p[1] / CELDA)

    def de(self, p):
        """El nombre de la parroquia, o None fuera de los dos cantones."""
        llave = self._celda(p)
        if llave in self.partidas:
            llave = (round(p[0], 4), round(p[1], 4))
        if llave not in self.recordados:
            self.recordados[llave] = (
                self._buscar(self.parroquias, p) if self._buscar(self.cantones, p) else None
            )
        return self.recordados[llave]

    @staticmethod
    def _buscar(filas, p):
        for _, nombre, anillo, (sur, norte, oeste, este) in filas:
            if sur <= p[0] <= norte and oeste <= p[1] <= este and geo.contiene(anillo, p):
                return nombre
        return None


def centro(puntos):
    """El centro del recuadro, o el punto propio mas cercano a el si es una linea."""
    lats, lons = [p[0] for p in puntos], [p[1] for p in puntos]
    medio = ((min(lats) + max(lats)) / 2, (min(lons) + max(lons)) / 2)
    return min(puntos, key=lambda p: (geo.distancia(p, medio), p))


def fila(sitio, tipo, sector, punto=None):
    lats, lons = [p[0] for p in sitio.puntos], [p[1] for p in sitio.puntos]
    lat, lon = punto or centro(sitio.puntos)
    numeros = [lat, lon, min(lats), min(lons), max(lats), max(lons)]
    return [sitio.nombre, tipo, sector, *(f"{n:.6f}" for n in numeros), sitio.rango]


def rango_de_sitio(etiquetas):
    # Una tienda sin marca suele llevar el nombre de su dueno.
    if "shop" in etiquetas and etiquetas["shop"] != "mall" and "brand" not in etiquetas:
        etiquetas = {k: v for k, v in etiquetas.items() if k != "shop"}
    rangos = [
        rango
        for (k, v), rango in SITIOS.items()
        if etiquetas.get(k) == v
    ]
    if not rangos:
        return None
    return max(4, min(rangos)) if MENOR.match(etiquetas.get("name", "")) else min(rangos)


def extraer(archivo):
    """Todas las filas del catalogo, sin repetidos y en orden estable."""
    lineas, limites, areas = {}, [], []
    sueltos, vias = [], []
    lector = osmium.FileProcessor(archivo).with_locations("sparse_mem_array")
    for objeto in lector.with_filter(osmium.filter.EmptyTagFilter()):
        t = objeto.tags
        if objeto.is_node():
            if "place" in t or "name" in t or "addr:housenumber" in t:
                sueltos.append((dict(t), [(objeto.lat, objeto.lon)]))
        elif objeto.is_way():
            puntos = [(n.lat, n.lon) for n in objeto.nodes if n.location.valid()]
            if not puntos:
                continue
            if "boundary" in t or "admin_level" in t:
                lineas[objeto.id] = puntos
            if t.get("highway") in VIAS and "name" in t:
                vias.append((limpio(t["name"]), VIAS[t["highway"]], [n.ref for n in objeto.nodes], puntos))
            elif "name" in t or "addr:housenumber" in t:
                sueltos.append((dict(t), puntos))
        elif t.get("boundary") == "administrative" and t.get("admin_level") in ("6", "8", "9"):
            limites.append(
                (t["admin_level"], t.get("name"), [m.ref for m in objeto.members if m.type == "w"])
            )
        elif t.get("type") == "multipolygon" and "name" in t:
            areas.append((dict(t), [m.ref for m in objeto.members if m.type == "w"]))
    # Los miembros de las relaciones no siempre llevan etiquetas propias: se leen aparte.
    faltan = {p for _, _, partes in limites for p in partes} | {p for _, partes in areas for p in partes}
    faltan -= lineas.keys()
    for via in osmium.FileProcessor(archivo, osmium.osm.NODE | osmium.osm.WAY).with_locations(
        "sparse_mem_array"
    ).with_filter(osmium.filter.IdFilter(faltan).enable_for(osmium.osm.WAY)).with_filter(
        osmium.filter.EntityFilter(osmium.osm.WAY)
    ):
        lineas[via.id] = [(n.lat, n.lon) for n in via.nodes if n.location.valid()]
    sectores = Sectores(limites, lineas)
    sueltos += [
        (etiquetas, [p for parte in partes for p in lineas.get(parte, ())]) for etiquetas, partes in areas
    ]
    filas = [
        *barrios(sectores, sueltos),
        *calles(sectores, vias),
        *cruces(sectores, vias),
        *sitios(sectores, sueltos),
        *direcciones(sectores, sueltos),
    ]
    return sorted(filas, key=lambda f: (f[1], f[9], f[2], clave(f[0]), f[0], f[3], f[4]))


def barrios(sectores, objetos):
    juntos = {}
    for _, nombre, anillo, _ in sectores.parroquias:
        if sectores.de(geo.centroide(anillo)) == nombre:
            sitio = Sitio(nombre, 1)
            sitio.puntos = anillo
            juntos[clave(nombre), nombre] = (sitio, nombre, geo.centroide(anillo))
    for t, puntos in objetos:
        rango = BARRIOS.get(t.get("place"))
        if (
            rango is None
            and t.get("landuse") == "residential"
            and puntos
            and diagonal(puntos) >= RESIDENCIAL_MINIMO_M
        ):
            rango = 4
        agregar(juntos, sectores, limpio(t.get("name")), rango, puntos)
    return [fila(s, "NEIGHBORHOOD", sector, punto) for s, sector, punto in juntos.values()]


def agregar(juntos, sectores, nombre, rango, puntos):
    """Suma un lugar; si ya hay otro igual en el mismo sector queda el de recuadro mas grande."""
    if rango is None or not nombre or not puntos:
        return
    lats, lons = [p[0] for p in puntos], [p[1] for p in puntos]
    punto = ((min(lats) + max(lats)) / 2, (min(lons) + max(lons)) / 2)
    sector = sectores.de(punto)
    if sector is None:
        return
    sitio = Sitio(nombre, rango)
    sitio.puntos = puntos
    llave = (clave(nombre) or nombre, sector)
    otro = juntos.get(llave)
    if otro is None or diagonal(puntos) > diagonal(otro[0].puntos):
        if otro:
            sitio.rango = min(rango, otro[0].rango)
        juntos[llave] = (sitio, sector, punto)


def diagonal(puntos):
    lats, lons = [p[0] for p in puntos], [p[1] for p in puntos]
    return geo.distancia((min(lats), min(lons)), (max(lats), max(lons)))


def calles(sectores, vias):
    """Una fila por calle y sector, con el recuadro de lo que la calle ocupa en ese sector."""
    juntas = {}
    for nombre, rango, _, puntos in vias:
        if not nombre:
            continue
        for p in puntos:
            sector = sectores.de(p)
            if sector:
                sitio = juntas.setdefault((clave(nombre) or nombre, sector), Sitio(nombre, rango))
                sitio.rango = min(sitio.rango, rango)
                sitio.puntos.append(p)
    return [fila(sitio, "STREET", sector) for (_, sector), sitio in juntas.items()]


def cruces(sectores, vias):
    """«Amazonas y Naciones Unidas»: una fila por par de calles y sector, aunque se toquen varias veces."""
    por_nodo, lugar = defaultdict(dict), {}
    for nombre, rango, nodos, puntos in vias:
        if nombre and rango <= 6 and len(nodos) == len(puntos):
            for nodo, p in zip(nodos, puntos):
                previo = por_nodo[nodo].get(clave(nombre))
                por_nodo[nodo][clave(nombre)] = (min(rango, previo[0]) if previo else rango, nombre)
                lugar[nodo] = p
    juntos = {}
    for nodo, calles_del_nodo in por_nodo.items():
        nombres = sorted((rango, nombre, llave) for llave, (rango, nombre) in calles_del_nodo.items() if llave)
        for i, a in enumerate(nombres):
            for b in nombres[i + 1 :]:
                sector = sectores.de(lugar[nodo])
                if sector:
                    llave = (*sorted((a[2], b[2])), sector)
                    corto = f"{TIPO_DE_VIA.sub('', a[1])} y {TIPO_DE_VIA.sub('', b[1])}"
                    sitio = juntos.setdefault(llave, Sitio(corto, min(9, max(a[0], b[0]) + 1)))
                    sitio.puntos.append(lugar[nodo])
    return [fila(sitio, "INTERSECTION", llave[2]) for llave, sitio in juntos.items()]


def sitios(sectores, objetos):
    juntos = {}
    for t, puntos in objetos:
        nombre = limpio(t.get("name"))
        agregar(juntos, sectores, nombre, rango_de_sitio(t), puntos)
    return [fila(s, "POI", sector, punto) for s, sector, punto in juntos.values()]


def direcciones(sectores, objetos):
    """Calle y numero, sin el nombre de quien este ahi."""
    juntas = {}
    for t, puntos in objetos:
        calle, numero = limpio(t.get("addr:street")), t.get("addr:housenumber", "").strip()
        if calle and re.search(r"\d", numero) and len(numero) <= 20:
            numero = limpio(numero)
            if numero:
                agregar(juntas, sectores, limpio(f"{calle} {numero}"), 6, puntos)
    return [fila(s, "ADDRESS", sector, punto) for s, sector, punto in juntas.values()]


def escribir(filas, destino):
    """CSV comprimido y siempre igual byte a byte: sin fecha ni nombre en la cabecera gzip."""
    texto = io.StringIO()
    salida = csv.writer(texto, lineterminator="\n")
    salida.writerow(COLUMNAS)
    salida.writerows(filas)
    with open(destino, "wb") as archivo:
        with gzip.GzipFile(filename="", mode="wb", compresslevel=9, fileobj=archivo, mtime=0) as gz:
            gz.write(texto.getvalue().encode("utf-8"))
    return len(texto.getvalue().encode("utf-8"))
