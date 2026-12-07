package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Polygon;

public interface PolygonFormat {

    String escribir(Polygon polygon);

    Polygon leer(String texto);
}
