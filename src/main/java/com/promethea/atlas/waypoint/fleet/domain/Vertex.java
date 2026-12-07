package com.promethea.atlas.waypoint.fleet.domain;

public record Vertex(double lat, double lon) {

    public Vertex {
        if (lat < -90 || lat > 90) {
            throw new InvalidPolygonException("Latitud fuera de rango: " + lat);
        }
        if (lon < -180 || lon > 180) {
            throw new InvalidPolygonException("Longitud fuera de rango: " + lon);
        }
    }
}
