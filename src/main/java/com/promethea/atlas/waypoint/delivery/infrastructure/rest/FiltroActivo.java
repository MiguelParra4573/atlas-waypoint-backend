package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.domain.InvalidLocationFilterException;
import java.util.Locale;
import java.util.Optional;

/** Interpreta el parámetro {@code active}: {@code true}, {@code false} o {@code all}. */
final class FiltroActivo {

    private FiltroActivo() {}

    static Optional<Boolean> desde(String active) {
        return switch (active.toLowerCase(Locale.ROOT)) {
            case "true" -> Optional.of(true);
            case "false" -> Optional.of(false);
            case "all" -> Optional.empty();
            default -> throw new InvalidLocationFilterException(active);
        };
    }
}
