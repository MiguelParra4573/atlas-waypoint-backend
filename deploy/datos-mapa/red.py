"""La red vial transitable de OpenStreetMap y el camino mas rapido por ella.

El grafo es por tramos y no por cruces: asi se respetan, ademas del sentido de cada via, las
restricciones de giro, y ningun recorrido da media vuelta en plena calle.
"""

import heapq
from collections import Counter, defaultdict

import osmium

import geometria as geo

# Velocidad de referencia en km/h. Baja en calles locales para que el camino prefiera avenidas.
VELOCIDAD = {
    "motorway": 65,
    "trunk": 60,
    "primary": 48,
    "secondary": 40,
    "tertiary": 32,
    "unclassified": 18,
    "residential": 15,
    "motorway_link": 40,
    "trunk_link": 40,
    "primary_link": 35,
    "secondary_link": 30,
    "tertiary_link": 25,
}
VEDADO = {"no", "private", "customers", "destination", "delivery", "permit", "forestry", "agricultural"}
SEGUNDOS_POR_GIRO = 8
SEGUNDOS_POR_GIRO_CERRADO = 40


def sentidos(etiquetas):
    """(ida, vuelta) para un auto, o (False, False) si la via no es transitable."""
    if etiquetas.get("highway") not in VELOCIDAD:
        return False, False
    # La etiqueta mas especifica manda sobre la general.
    for clave in ("motorcar", "motor_vehicle", "vehicle", "access"):
        if clave in etiquetas:
            if etiquetas[clave] in VEDADO:
                return False, False
            break
    sentido = etiquetas.get("oneway")
    if sentido in ("reversible", "alternating"):
        return False, False
    if sentido in ("-1", "reverse"):
        return False, True
    rotonda = etiquetas.get("junction") in ("roundabout", "circular")
    if sentido in ("yes", "true", "1") or (
        sentido != "no" and (rotonda or etiquetas["highway"] == "motorway")
    ):
        return True, False
    return True, True


class Tramo:
    """Una via entre dos cruces, en uno de sus sentidos."""

    __slots__ = ("desde", "hasta", "via", "puntos", "segundos", "entrada", "salida", "nombre")

    def __init__(self, desde, hasta, via, puntos, velocidad, nombre):
        self.desde, self.hasta, self.via, self.puntos = desde, hasta, via, puntos
        self.segundos = geo.largo(puntos) / velocidad * 3.6
        self.entrada = geo.rumbo(puntos[0], puntos[1])
        self.salida = geo.rumbo(puntos[-2], puntos[-1])
        self.nombre = nombre


class Red:
    def __init__(self, archivo):
        vias, restricciones = [], []
        usos = Counter()
        lector = (
            osmium.FileProcessor(archivo)
            .with_locations("sparse_mem_array")
            .with_filter(osmium.filter.KeyFilter("highway", "restriction"))
        )
        for objeto in lector:
            if objeto.is_way():
                etiquetas = dict(objeto.tags)
                ida, vuelta = sentidos(etiquetas)
                nodos = [(n.ref, (n.lat, n.lon)) for n in objeto.nodes if n.location.valid()]
                nodos = [n for i, n in enumerate(nodos) if i == 0 or n != nodos[i - 1]]
                if (ida or vuelta) and len(nodos) > 1:
                    vias.append((objeto.id, etiquetas, nodos, ida, vuelta))
                    usos.update(n[0] for n in nodos)
                    usos.update((nodos[0][0], nodos[-1][0]))
            elif objeto.is_relation() and objeto.tags.get("type") == "restriction":
                restricciones.append(
                    (objeto.tags.get("restriction", ""), [(m.type, m.ref, m.role) for m in objeto.members])
                )
        self.tramos = []
        for via, etiquetas, nodos, ida, vuelta in vias:
            velocidad, nombre = VELOCIDAD[etiquetas["highway"]], etiquetas.get("name")
            inicio = 0
            for i in range(1, len(nodos)):
                if usos[nodos[i][0]] > 1:
                    puntos = [n[1] for n in nodos[inicio : i + 1]]
                    a, b = nodos[inicio][0], nodos[i][0]
                    if ida:
                        self.tramos.append(Tramo(a, b, via, puntos, velocidad, nombre))
                    if vuelta:
                        self.tramos.append(Tramo(b, a, via, puntos[::-1], velocidad, nombre))
                    inicio = i
        self.salen = defaultdict(list)
        for i, tramo in enumerate(self.tramos):
            self.salen[tramo.desde].append(i)
        self._leer_restricciones(restricciones)

    def _leer_restricciones(self, restricciones):
        self.prohibidos, self.obligados = defaultdict(set), defaultdict(set)
        for tipo, miembros in restricciones:
            de = [ref for clase, ref, papel in miembros if papel == "from" and clase == "w"]
            por = [ref for clase, ref, papel in miembros if papel == "via" and clase == "n"]
            a = [ref for clase, ref, papel in miembros if papel == "to" and clase == "w"]
            if len(por) != 1:
                continue
            for origen in de:
                if tipo.startswith("no_"):
                    self.prohibidos[origen, por[0]].update(a)
                elif tipo.startswith("only_"):
                    self.obligados[origen, por[0]].update(a)

    def puede_seguir(self, i, j):
        """Si del tramo i se puede pasar al j, que sale del cruce al que llega el i."""
        a, b = self.tramos[i], self.tramos[j]
        if a.via == b.via and a.puntos[-2] == b.puntos[1]:
            return False
        if b.via in self.prohibidos.get((a.via, a.hasta), ()):
            return False
        obligados = self.obligados.get((a.via, a.hasta))
        return not obligados or b.via in obligados

    def costo_de_giro(self, i, j):
        angulo = geo.giro(self.tramos[i].salida, self.tramos[j].entrada)
        if angulo > 140:
            return SEGUNDOS_POR_GIRO_CERRADO
        return SEGUNDOS_POR_GIRO if angulo > 45 else 0

    def conectados(self, permitidos):
        """Los tramos del mayor conjunto en el que de cualquiera se llega a cualquiera."""
        siguen = {
            i: [j for j in self.salen[self.tramos[i].hasta] if j in permitidos and self.puede_seguir(i, j)]
            for i in permitidos
        }
        vienen = defaultdict(list)
        for i, lista in siguen.items():
            for j in lista:
                vienen[j].append(i)
        orden, vistos = [], set()
        for raiz in sorted(permitidos):
            if raiz in vistos:
                continue
            vistos.add(raiz)
            pila = [(raiz, iter(siguen[raiz]))]
            while pila:
                nodo, resto = pila[-1]
                for j in resto:
                    if j not in vistos:
                        vistos.add(j)
                        pila.append((j, iter(siguen[j])))
                        break
                else:
                    orden.append(nodo)
                    pila.pop()
        mayor, vistos = set(), set()
        for raiz in reversed(orden):
            if raiz in vistos:
                continue
            grupo, pila = {raiz}, [raiz]
            while pila:
                for j in vienen[pila.pop()]:
                    if j not in vistos and j not in grupo:
                        grupo.add(j)
                        pila.append(j)
            vistos |= grupo
            if len(grupo) > len(mayor):
                mayor = grupo
        return mayor

    def camino(self, desde, metas, permitidos):
        """Tramos despues de `desde` hasta la primera de `metas`, incluida, y su costo."""
        costo, previo = {desde: 0}, {}
        cola, cerrados = [(0, desde)], set()
        while cola:
            c, i = heapq.heappop(cola)
            if i in cerrados:
                continue
            cerrados.add(i)
            if i in metas and i in previo:
                ruta, k = [i], previo[i]
                while k != desde:
                    ruta.append(k)
                    k = previo[k]
                return ruta[::-1], c
            for j in self.salen[self.tramos[i].hasta]:
                if j in permitidos and self.puede_seguir(i, j):
                    nuevo = c + self.costo_de_giro(i, j) + self.tramos[j].segundos
                    if nuevo < costo.get(j, float("inf")):
                        costo[j], previo[j] = nuevo, i
                        heapq.heappush(cola, (nuevo, j))
        return None, float("inf")
