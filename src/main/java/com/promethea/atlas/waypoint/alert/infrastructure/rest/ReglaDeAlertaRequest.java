package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.CambioDeRegla;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Cuerpo de {@code PUT /alert-rules/{type}}; el rango de cada parámetro lo valida el caso de uso.
 */
public record ReglaDeAlertaRequest(
        @NotNull Boolean enabled,
        @NotBlank String severity,
        @Nullable Integer lecturasDeExceso,
        @Nullable Integer paradaMinimaS,
        @Nullable Integer limiteGlobalKmh,
        @Nullable Integer sinSenalS) {

    CambioDeRegla aCambio() {
        return new CambioDeRegla(
                Boolean.TRUE.equals(enabled),
                severity,
                lecturasDeExceso,
                paradaMinimaS,
                limiteGlobalKmh,
                sinSenalS);
    }
}
