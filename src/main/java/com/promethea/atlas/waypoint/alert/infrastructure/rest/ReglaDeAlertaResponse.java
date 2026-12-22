package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una regla de alerta tal como la ve la pantalla de Configuración. */
public record ReglaDeAlertaResponse(
        String type,
        boolean enabled,
        String severity,
        @Nullable Integer lecturasDeExceso,
        @Nullable Integer paradaMinimaS,
        @Nullable Integer limiteGlobalKmh,
        @Nullable Integer sinSenalS,
        @Nullable OffsetDateTime updatedAt,
        @Nullable UUID updatedBy) {

    static ReglaDeAlertaResponse desde(ReglaDeAlerta r) {
        return new ReglaDeAlertaResponse(
                r.type().name(),
                r.enabled(),
                r.severity().name(),
                r.lecturasDeExceso(),
                r.paradaMinimaS(),
                r.limiteGlobalKmh(),
                r.sinSenalS(),
                r.updatedAt(),
                r.updatedBy());
    }
}
