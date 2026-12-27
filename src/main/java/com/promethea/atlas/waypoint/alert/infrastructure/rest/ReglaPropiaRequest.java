package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.CambioDeHorario;
import com.promethea.atlas.waypoint.alert.application.CambioDeRegla;
import com.promethea.atlas.waypoint.alert.application.CambioDeReglaPropia;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Cuerpo de {@code POST} y {@code PUT /alert-rules/custom}; el tipo, el nombre, los rangos y los
 * tipos de vehículo los valida el caso de uso.
 */
public record ReglaPropiaRequest(
        @Nullable String type,
        @Nullable String name,
        @NotNull Boolean enabled,
        @NotBlank String severity,
        @Nullable Integer lecturasDeExceso,
        @Nullable Integer paradaMinimaS,
        @Nullable Integer limiteGlobalKmh,
        @Nullable Integer sinSenalS,
        @Nullable List<@Nullable String> vehicleTypes,
        @Nullable String geofenceId,
        @Nullable CambioDeHorario horario) {

    CambioDeReglaPropia aCambio() {
        return new CambioDeReglaPropia(
                type,
                name,
                vehicleTypes,
                new CambioDeRegla(
                        Boolean.TRUE.equals(enabled),
                        severity,
                        lecturasDeExceso,
                        paradaMinimaS,
                        limiteGlobalKmh,
                        sinSenalS),
                geofenceId,
                horario);
    }
}
