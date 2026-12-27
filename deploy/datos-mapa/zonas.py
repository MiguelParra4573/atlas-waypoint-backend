"""Contornos reales para las geocercas: limites administrativos, predios y calles."""

import heapq
from collections import defaultdict

import osmium

import geometria as geo


class Contornos:
    """Lo que hace falta para armar una zona: parroquias, predios con nombre y calles con nombre."""

    def __init__(self, archivo):
        self.parroquias, self.predios = {}, {}
        lineas, limites, predios = {}, [], []
        self.calles = defaultdict(list)
        lector = osmium.FileProcessor(archivo).with_locations("sparse_mem_array")
        for objeto in lector:
            if objeto.is_way():
                puntos = [(n.lat, n.lon) for n in objeto.nodes if n.location.valid()]
                lineas[objeto.id] = puntos
                nombre = objeto.tags.get("name")
                if nombre and objeto.tags.get("highway"):
                    self.calles[nombre].append(puntos)
                elif nombre and len(puntos) > 3 and puntos[0] == puntos[-1]:
                    predios.append((nombre, dict(objeto.tags), [puntos]))
            elif objeto.is_relation():
                partes = [m.ref for m in objeto.members if m.type == "w" and m.role != "inner"]
                etiquetas = dict(objeto.tags)
                if etiquetas.get("boundary") == "administrative":
                    limites.append((etiquetas.get("admin_level"), etiquetas.get("name"), partes))
                elif etiquetas.get("type") == "multipolygon" and "name" in etiquetas:
                    predios.append((etiquetas["name"], etiquetas, partes))
        for nivel, nombre, partes in limites:
            if nivel in ("6", "8", "9") and all(p in lineas for p in partes):
                self.parroquias[nivel, nombre] = [lineas[p] for p in partes]
        for nombre, etiquetas, partes in predios:
            if all(isinstance(p, list) or p in lineas for p in partes):
                self.predios.setdefault(nombre, []).append(
                    (etiquetas, [p if isinstance(p, list) else lineas[p] for p in partes])
                )

    def union(self, nivel, nombres):
        """El contorno de varias parroquias vecinas: el limite que comparten dos se anula."""
        tramos = set()
        for nombre in nombres:
            for linea in self.parroquias[nivel, nombre]:
                for a, b in zip(linea, linea[1:]):
                    if a != b:
                        tramos ^= {(min(a, b), max(a, b))}
        return mayor_anillo(tramos)

    def predio(self, nombre, clave=None):
        """El predio mas grande con ese nombre."""
        anillos = [
            mayor_anillo({(min(a, b), max(a, b)) for l in partes for a, b in zip(l, l[1:]) if a != b})
            for etiquetas, partes in self.predios[nombre]
            if clave is None or clave in etiquetas
        ]
        return max(anillos, key=lambda anillo: abs(geo.area_con_signo(anillo)))

    def manzana(self, calles, cerca):
        """El contorno que forman varias calles seguidas; cada esquina es el cruce de dos."""
        grafos = [self._grafo(nombre, cerca) for nombre in calles]
        esquinas = []
        for a, b in zip(grafos, grafos[1:] + grafos[:1]):
            comunes = a.keys() & b.keys()
            if not comunes:
                i = grafos.index(a)
                raise ValueError(f"{calles[i]} no cruza {calles[(i + 1) % len(calles)]}")
            esquinas.append(min(sorted(comunes), key=lambda p: geo.distancia(p, cerca)))
        anillo = []
        for i, grafo in enumerate(grafos):
            anillo += _mas_corto(grafo, esquinas[i - 1], esquinas[i], calles[i])[:-1]
        return anillo

    def linea(self, calle, desde, hasta):
        """El tramo de una calle entre los puntos suyos mas cercanos a dos lugares."""
        grafo = self._grafo(calle, desde, 30_000)
        a = min(sorted(grafo), key=lambda p: geo.distancia(p, desde))
        # Las dos calzadas de una autopista no se tocan: el final va en la misma que el inicio.
        alcanzables, pila = {a}, [a]
        while pila:
            nuevos = grafo[pila.pop()] - alcanzables
            alcanzables |= nuevos
            pila += nuevos
        b = min(sorted(alcanzables), key=lambda p: geo.distancia(p, hasta))
        return _mas_corto(grafo, a, b, calle)

    def _grafo(self, calle, cerca, radio=2_000):
        grafo = defaultdict(set)
        for linea in self.calles[calle]:
            for a, b in zip(linea, linea[1:]):
                if a != b and geo.distancia(a, cerca) < radio:
                    grafo[a].add(b)
                    grafo[b].add(a)
        return grafo


def mayor_anillo(tramos):
    vecinos = defaultdict(set)
    for a, b in tramos:
        vecinos[a].add(b)
        vecinos[b].add(a)
    anillos = []
    while vecinos:
        inicio = min(vecinos)
        anillo, actual = [inicio], inicio
        while vecinos[actual]:
            siguiente = min(vecinos[actual])
            vecinos[actual].discard(siguiente)
            vecinos[siguiente].discard(actual)
            if siguiente in anillo:
                corte = anillo.index(siguiente)
                anillos.append(anillo[corte:])
                anillo = anillo[: corte + 1]
            else:
                anillo.append(siguiente)
            actual = siguiente
        for punto in [p for p, lista in vecinos.items() if not lista]:
            del vecinos[punto]
    anillos = [a for a in anillos if len(a) > 2]
    if not anillos:
        raise ValueError("los limites no cierran ningun anillo")
    return max(anillos, key=lambda a: abs(geo.area_con_signo(a)))


def _mas_corto(grafo, desde, hasta, calle):
    cola, previo, vistos = [(0, desde, None)], {}, set()
    while cola:
        metros, punto, de = heapq.heappop(cola)
        if punto in vistos:
            continue
        vistos.add(punto)
        previo[punto] = de
        if punto == hasta:
            camino = [punto]
            while previo[camino[-1]] is not None:
                camino.append(previo[camino[-1]])
            return camino[::-1]
        for otro in grafo[punto]:
            if otro not in vistos:
                heapq.heappush(cola, (metros + geo.distancia(punto, otro), otro, punto))
    raise ValueError(f"{calle} no une las dos esquinas")
