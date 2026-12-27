package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.CambioDePicoYPlaca;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Cuerpo de {@code PUT /alert-rules/pico-y-placa}; el contenido lo valida el caso de uso. */
public record PicoYPlacaRequest(
        @NotNull Boolean enabled,
        @NotBlank String severity,
        @Nullable String geofenceId,
        @NotNull List<@NotNull @Valid Franja> timeRanges,
        @NotNull Map<String, @NotNull List<@NotNull Integer>> digitsByDay,
        @NotNull List<@NotNull String> excludedVehicleTypes) {

    /** Horas como {@code HH:mm}. */
    public record Franja(@NotNull String start, @NotNull String end) {}

    CambioDePicoYPlaca aCambio() {
        return new CambioDePicoYPlaca(
                Boolean.TRUE.equals(enabled),
                severity,
                geofenceId,
                timeRanges.stream()
                        .map(f -> new CambioDePicoYPlaca.Franja(f.start(), f.end()))
                        .toList(),
                digitsByDay,
                excludedVehicleTypes);
    }
}
