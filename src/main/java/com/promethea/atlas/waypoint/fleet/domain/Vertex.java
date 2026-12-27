package com.promethea.atlas.waypoint.fleet.domain;

public record Vertex(double lat, double lon) {

    public Vertex {
        if (lat < -90 || lat > 90) {
            throw new InvalidPolygonException(
                    "La latitud " + lat + " no es válida: debe estar entre -90 y 90.");
        }
        if (lon < -180 || lon > 180) {
            throw new InvalidPolygonException(
                    "La longitud " + lon + " no es válida: debe estar entre -180 y 180.");
        }
    }
}
