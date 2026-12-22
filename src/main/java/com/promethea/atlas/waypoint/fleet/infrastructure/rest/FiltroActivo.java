package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.InvalidActiveFilterException;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** El parámetro {@code ?active=true|false|all} de los listados: {@code all} es no filtrar. */
final class FiltroActivo {

    private FiltroActivo() {}

    static @Nullable Boolean aFiltro(String active) {
        return switch (active.toLowerCase(Locale.ROOT)) {
            case "true" -> Boolean.TRUE;
            case "false" -> Boolean.FALSE;
            case "all" -> null;
            default -> throw new InvalidActiveFilterException(active);
        };
    }
}
