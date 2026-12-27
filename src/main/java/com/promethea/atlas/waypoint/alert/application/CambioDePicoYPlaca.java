package com.promethea.atlas.waypoint.alert.application;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Lo que llega para guardar la configuración de pico y placa, sin validar.
 *
 * @param digitsByDay clave: el día en inglés ({@code MONDAY}); valor: sus dígitos
 */
public record CambioDePicoYPlaca(
        boolean enabled,
        String severity,
        @Nullable String geofenceId,
        List<Franja> timeRanges,
        Map<String, List<Integer>> digitsByDay,
        List<String> excludedVehicleTypes) {

    /** Horas como {@code HH:mm}. */
    public record Franja(String start, String end) {}
}
