package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.FranjaHoraria;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** La configuración de pico y placa tal como la ve la pantalla. */
public record PicoYPlacaResponse(
        boolean enabled,
        String severity,
        @Nullable UUID geofenceId,
        List<Franja> timeRanges,
        Map<String, List<Integer>> digitsByDay,
        List<String> excludedVehicleTypes,
        @Nullable OffsetDateTime updatedAt,
        @Nullable UUID updatedBy) {

    /** Horas como {@code HH:mm}. */
    public record Franja(String start, String end) {

        private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

        static Franja desde(FranjaHoraria franja) {
            return new Franja(HORA.format(franja.inicio()), HORA.format(franja.fin()));
        }
    }

    static PicoYPlacaResponse desde(ConfiguracionPicoYPlaca c) {
        var dias = new LinkedHashMap<String, List<Integer>>();
        c.calendario()
                .digitosPorDia()
                .forEach((dia, digitos) -> dias.put(dia.name(), List.copyOf(digitos)));
        return new PicoYPlacaResponse(
                c.enabled(),
                c.severity().name(),
                c.geofenceId(),
                c.calendario().franjas().stream().map(Franja::desde).toList(),
                dias,
                c.tiposExcluidos(),
                c.updatedAt(),
                c.updatedBy());
    }
}
