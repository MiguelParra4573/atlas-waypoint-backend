package com.promethea.atlas.waypoint.place.infrastructure.rest;

import com.promethea.atlas.waypoint.place.domain.Place;
import java.util.List;

/** Sin paginación: un buscador enseña los mejores y se afina escribiendo más. */
public record PlaceListResponse(List<PlaceResponse> items) {

    public static PlaceListResponse desde(List<Place> lugares) {
        return new PlaceListResponse(lugares.stream().map(PlaceResponse::desde).toList());
    }
}
