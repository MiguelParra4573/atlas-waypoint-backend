package com.promethea.atlas.waypoint.fleet.domain;

import java.util.List;

public record Polygon(List<Vertex> vertices) {

    public Polygon {
        vertices = List.copyOf(vertices);
        if (vertices.size() > 1 && vertices.get(0).equals(vertices.get(vertices.size() - 1))) {
            vertices = vertices.subList(0, vertices.size() - 1);
        }
        if (vertices.size() < 3) {
            throw new InvalidPolygonException(
                    "Un polígono debe tener al menos tres vértices, pero se recibieron "
                            + vertices.size());
        }
    }

    /**
     * Rechaza el polígono cuyos lados se cruzan o se tocan entre sí (un "moño"). Los lados
     * contiguos comparten un vértice por definición y no cuentan.
     */
    public void exigirSinCruces() {
        int n = vertices.size();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                boolean contiguos = j == i + 1 || (i == 0 && j == n - 1);
                if (!contiguos
                        && ladosSeCortan(
                                vertices.get(i),
                                vertices.get((i + 1) % n),
                                vertices.get(j),
                                vertices.get((j + 1) % n))) {
                    throw new InvalidPolygonException(
                            "El polígono no puede cruzarse consigo mismo: los lados "
                                    + (i + 1)
                                    + " y "
                                    + (j + 1)
                                    + " se cortan");
                }
            }
        }
    }

    private static boolean ladosSeCortan(Vertex a, Vertex b, Vertex c, Vertex d) {
        int o1 = orientacion(a, b, c);
        int o2 = orientacion(a, b, d);
        int o3 = orientacion(c, d, a);
        int o4 = orientacion(c, d, b);
        if (o1 != o2 && o3 != o4) {
            return true;
        }
        return (o1 == 0 && enElRectangulo(a, b, c))
                || (o2 == 0 && enElRectangulo(a, b, d))
                || (o3 == 0 && enElRectangulo(c, d, a))
                || (o4 == 0 && enElRectangulo(c, d, b));
    }

    /** Signo del producto cruzado: 0 si los tres puntos son colineales, con tolerancia. */
    private static int orientacion(Vertex a, Vertex b, Vertex c) {
        double cruz =
                (b.lon() - a.lon()) * (c.lat() - a.lat())
                        - (b.lat() - a.lat()) * (c.lon() - a.lon());
        if (Math.abs(cruz) < 1e-12) {
            return 0;
        }
        return cruz > 0 ? 1 : 2;
    }

    private static boolean enElRectangulo(Vertex a, Vertex b, Vertex p) {
        return p.lon() >= Math.min(a.lon(), b.lon())
                && p.lon() <= Math.max(a.lon(), b.lon())
                && p.lat() >= Math.min(a.lat(), b.lat())
                && p.lat() <= Math.max(a.lat(), b.lat());
    }

    public boolean contiene(Vertex punto) {
        for (int i = 0; i < vertices.size(); i++) {
            int j = (i + vertices.size() - 1) % vertices.size();
            if (sobreElLado(vertices.get(j), vertices.get(i), punto)) {
                return true;
            }
        }
        boolean dentro = false;
        for (int i = 0; i < vertices.size(); i++) {
            int j = (i + vertices.size() - 1) % vertices.size();
            Vertex vi = vertices.get(i);
            Vertex vj = vertices.get(j);
            if ((vi.lat() > punto.lat()) != (vj.lat() > punto.lat())
                    && (punto.lon()
                            < (vj.lon() - vi.lon())
                                            * (punto.lat() - vi.lat())
                                            / (vj.lat() - vi.lat())
                                    + vi.lon())) {
                dentro = !dentro;
            }
        }
        return dentro;
    }

    private boolean sobreElLado(Vertex a, Vertex b, Vertex p) {
        double cross =
                (b.lon() - a.lon()) * (p.lat() - a.lat())
                        - (b.lat() - a.lat()) * (p.lon() - a.lon());
        if (Math.abs(cross) > 1e-9) {
            return false;
        }
        double minX = Math.min(a.lon(), b.lon());
        double maxX = Math.max(a.lon(), b.lon());
        double minY = Math.min(a.lat(), b.lat());
        double maxY = Math.max(a.lat(), b.lat());
        return p.lon() >= minX && p.lon() <= maxX && p.lat() >= minY && p.lat() <= maxY;
    }
}
