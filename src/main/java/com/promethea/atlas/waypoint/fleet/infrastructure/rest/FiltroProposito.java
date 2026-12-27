package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import com.promethea.atlas.waypoint.fleet.domain.InvalidPurposeFilterException;
import java.util.Arrays;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * El parámetro {@code ?purpose=} del listado de geocercas: sin él o {@code all} no filtra. Devuelve
 * el nombre y no el enumerado del dominio, porque la capa rest no devuelve tipos del dominio.
 */
final class FiltroProposito {

    private FiltroProposito() {}

    static @Nullable String aFiltro(@Nullable String purpose) {
        if (purpose == null || purpose.isBlank() || "all".equalsIgnoreCase(purpose)) {
            return null;
        }
        String nombre = purpose.toUpperCase(Locale.ROOT);
        if (Arrays.stream(GeofencePurpose.values()).noneMatch(p -> p.name().equals(nombre))) {
            throw new InvalidPurposeFilterException(purpose);
        }
        return nombre;
    }
}
