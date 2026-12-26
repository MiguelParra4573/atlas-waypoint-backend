package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una regla de alerta tal como la ve la pantalla de Configuración. */
public record ReglaDeAlertaResponse(
        @Nullable UUID id,
        String type,
        @Nullable String name,
        boolean deFabrica,
        List<String> vehicleTypes,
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
                r.id(),
                r.type().name(),
                r.name(),
                r.deFabrica(),
                r.vehicleTypes(),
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
