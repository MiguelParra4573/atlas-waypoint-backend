package com.promethea.atlas.waypoint.place.application;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Lo que se encontró para una dirección escrita.
 *
 * @param address el texto tal como llegó
 * @param location solo con {@link Status#RESOLVED}
 * @param candidates solo con {@link Status#AMBIGUOUS}: de 1 a 5, el más probable primero
 */
public record AddressMatch(
        String address,
        Status status,
        @Nullable AddressLocation location,
        List<AddressLocation> candidates) {

    public enum Status {
        RESOLVED,
        AMBIGUOUS,
        NOT_FOUND
    }
}
