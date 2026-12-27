"""Geometria plana sobre pares (lat, lon) en grados. Sin dependencias."""

import math

RADIO_TIERRA_M = 6_371_000
METROS_POR_GRADO = math.pi * RADIO_TIERRA_M / 180
# A la latitud de Quito el coseno varia menos de una diezmilesima en toda el area.
COSENO = math.cos(math.radians(-0.2))


def plano(p):
    """(lat, lon) a metros (este, norte)."""
    return p[1] * METROS_POR_GRADO * COSENO, p[0] * METROS_POR_GRADO


def geografico(x, y):
    return y / METROS_POR_GRADO, x / (METROS_POR_GRADO * COSENO)


def distancia(a, b):
    """Haversine, en metros: la misma formula que usa el simulador."""
    lat_a, lat_b = math.radians(a[0]), math.radians(b[0])
    h = (
        math.sin((lat_b - lat_a) / 2) ** 2
        + math.cos(lat_a) * math.cos(lat_b) * math.sin(math.radians(b[1] - a[1]) / 2) ** 2
    )
    return 2 * RADIO_TIERRA_M * math.asin(math.sqrt(h))


def largo(puntos):
    return sum(distancia(a, b) for a, b in zip(puntos, puntos[1:]))


def al_segmento(p, a, b):
    """Distancia en metros de p al segmento ab, con los tres en metros."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    cuadrado = dx * dx + dy * dy
    t = 0 if cuadrado == 0 else ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / cuadrado
    t = max(0, min(1, t))
    return math.hypot(p[0] - a[0] - t * dx, p[1] - a[1] - t * dy)


def rumbo(a, b):
    (xa, ya), (xb, yb) = plano(a), plano(b)
    return math.degrees(math.atan2(xb - xa, yb - ya)) % 360


def giro(antes, despues):
    """Angulo entre dos rumbos, de 0 (recto) a 180 (media vuelta)."""
    return abs((despues - antes + 180) % 360 - 180)


def simplificar(puntos, tolerancia):
    """Douglas-Peucker: ningun punto quitado queda a mas de la tolerancia, en metros."""
    metros = [plano(p) for p in puntos]
    quedan = {0, len(puntos) - 1}
    pila = [(0, len(puntos) - 1)]
    while pila:
        i, j = pila.pop()
        if j - i < 2:
            continue
        lejos, k = max((al_segmento(metros[k], metros[i], metros[j]), k) for k in range(i + 1, j))
        if lejos > tolerancia:
            quedan.add(k)
            pila += [(i, k), (k, j)]
    return [puntos[k] for k in sorted(quedan)]


def simplificar_anillo(anillo, tolerancia):
    """Un anillo abierto (sin repetir el primero). Lo parte por su punto mas lejano."""
    metros = [plano(p) for p in anillo]
    lejano = max(range(len(anillo)), key=lambda k: math.dist(metros[0], metros[k]))
    ida = simplificar(anillo[: lejano + 1], tolerancia)
    vuelta = simplificar(anillo[lejano:] + anillo[:1], tolerancia)
    return ida[:-1] + vuelta[:-1]


def area_con_signo(anillo):
    """Metros cuadrados; positiva si el anillo va en sentido antihorario."""
    m = [plano(p) for p in anillo]
    return sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(m, m[1:] + m[:1])) / 2


def centroide(anillo):
    ox, oy = plano(anillo[0])
    m = [(x - ox, y - oy) for x, y in map(plano, anillo)]
    doble = sx = sy = 0
    for a, b in zip(m, m[1:] + m[:1]):
        cruz = a[0] * b[1] - b[0] * a[1]
        doble += cruz
        sx += (a[0] + b[0]) * cruz
        sy += (a[1] + b[1]) * cruz
    if abs(doble) < 1e-6:
        return anillo[0]
    return geografico(ox + sx / (3 * doble), oy + sy / (3 * doble))


def contiene(anillo, p):
    dentro = False
    for a, b in zip(anillo, anillo[1:] + anillo[:1]):
        if (a[0] > p[0]) != (b[0] > p[0]) and p[1] < (b[1] - a[1]) * (p[0] - a[0]) / (
            b[0] - a[0]
        ) + a[1]:
            dentro = not dentro
    return dentro


def al_borde(anillo, p):
    """Metros de p al borde del anillo."""
    m = [plano(v) for v in anillo]
    q = plano(p)
    return min(al_segmento(q, a, b) for a, b in zip(m, m[1:] + m[:1]))


def ensanchar(anillo, metros):
    """Desplaza cada lado hacia afuera, para que una calle del borde quede dentro."""
    if area_con_signo(anillo) < 0:
        anillo = anillo[::-1]
    m = [plano(p) for p in anillo]
    salida = []
    for i, p in enumerate(m):
        a, b = m[i - 1], m[(i + 1) % len(m)]
        na = _normal(a, p)
        nb = _normal(p, b)
        if na[0] * nb[1] - na[1] * nb[0] > 0.5:
            # Una esquina hacia afuera de mas de 30 grados se corta, y no termina en punta.
            salida += [geografico(p[0] + n[0] * metros, p[1] + n[1] * metros) for n in (na, nb)]
            continue
        x, y = na[0] + nb[0], na[1] + nb[1]
        escala = metros * min(2 / (x * x + y * y), 2 / math.hypot(x, y)) if x or y else 0
        salida.append(geografico(p[0] + x * escala, p[1] + y * escala))
    return salida


def corredor(linea, metros):
    """La franja a cada lado de una linea abierta."""
    m = [plano(p) for p in linea]
    izquierda, derecha = [], []
    for i, p in enumerate(m):
        na = _normal(m[max(i - 1, 0)], m[max(i, 1)])
        nb = _normal(m[min(i, len(m) - 2)], m[min(i + 1, len(m) - 1)])
        x, y = na[0] + nb[0], na[1] + nb[1]
        escala = metros * min(2 / (x * x + y * y), 1.5 / math.hypot(x, y))
        derecha.append(geografico(p[0] + x * escala, p[1] + y * escala))
        izquierda.append(geografico(p[0] - x * escala, p[1] - y * escala))
    return derecha + izquierda[::-1]


def _normal(a, b):
    """Unitario a la derecha del avance de a hacia b."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    n = math.hypot(dx, dy)
    return dy / n, -dx / n


def lados_que_se_cortan(anillo):
    """Copia de Polygon.exigirSinCruces del backend, con su misma tolerancia."""
    n = len(anillo)
    for i in range(n):
        for j in range(i + 1, n):
            contiguos = j == i + 1 or (i == 0 and j == n - 1)
            if not contiguos and _se_cortan(
                anillo[i], anillo[(i + 1) % n], anillo[j], anillo[(j + 1) % n]
            ):
                return i + 1, j + 1
    return None


def _se_cortan(a, b, c, d):
    o1, o2 = _orientacion(a, b, c), _orientacion(a, b, d)
    o3, o4 = _orientacion(c, d, a), _orientacion(c, d, b)
    if o1 != o2 and o3 != o4:
        return True
    return (
        (o1 == 0 and _en_el_rectangulo(a, b, c))
        or (o2 == 0 and _en_el_rectangulo(a, b, d))
        or (o3 == 0 and _en_el_rectangulo(c, d, a))
        or (o4 == 0 and _en_el_rectangulo(c, d, b))
    )


def _orientacion(a, b, c):
    cruz = (b[1] - a[1]) * (c[0] - a[0]) - (b[0] - a[0]) * (c[1] - a[1])
    if abs(cruz) < 1e-12:
        return 0
    return 1 if cruz > 0 else 2


def _en_el_rectangulo(a, b, p):
    return min(a[0], b[0]) <= p[0] <= max(a[0], b[0]) and min(a[1], b[1]) <= p[1] <= max(a[1], b[1])
