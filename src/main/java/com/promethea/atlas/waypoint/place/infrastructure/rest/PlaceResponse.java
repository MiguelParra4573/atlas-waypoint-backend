package com.promethea.atlas.waypoint.place.infrastructure.rest;

import com.promethea.atlas.waypoint.place.domain.Place;
import java.util.UUID;

public record PlaceResponse(
        UUID id,
        String name,
        String kind,
        String sector,
        double lat,
        double lon,
        BoundsResponse bounds) {

    public record BoundsResponse(double minLat, double minLon, double maxLat, double maxLon) {}

    public static PlaceResponse desde(Place lugar) {
        Place.Bounds recuadro = lugar.bounds();
        return new PlaceResponse(
                lugar.id(),
                lugar.name(),
                lugar.kind().name(),
                lugar.sector(),
                lugar.lat(),
                lugar.lon(),
                new BoundsResponse(
                        recuadro.minLat(),
                        recuadro.minLon(),
                        recuadro.maxLat(),
                        recuadro.maxLon()));
    }
}
