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
