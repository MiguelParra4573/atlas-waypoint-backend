package com.promethea.atlas.waypoint.place.domain;

import java.util.UUID;

/**
 * Un lugar del catálogo. El centro es para marcarlo y el recuadro, para que el mapa sepa cuánto
 * acercarse: una calle ocupa mucho más que un cruce.
 *
 * @param sector la parroquia
 */
public record Place(
        UUID id,
        String name,
        PlaceKind kind,
        String sector,
        double lat,
        double lon,
        Bounds bounds) {

    public record Bounds(double minLat, double minLon, double maxLat, double maxLon) {}
}
