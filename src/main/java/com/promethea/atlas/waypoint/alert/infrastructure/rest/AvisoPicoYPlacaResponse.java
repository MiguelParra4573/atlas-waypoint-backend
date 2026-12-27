package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.ResumenPicoYPlaca;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** El aviso previo de pico y placa tal como lo ve la torre. */
public record AvisoPicoYPlacaResponse(
        LocalDate date,
        boolean enabled,
        boolean applies,
        @Nullable String reason,
        @Nullable String holidayName,
        List<Integer> digits,
        List<PicoYPlacaResponse.Franja> timeRanges,
        List<Vehiculo> vehicles) {

    /** Un vehículo con restricción ese día. */
    public record Vehiculo(UUID id, String plate) {}

    static AvisoPicoYPlacaResponse desde(ResumenPicoYPlaca r) {
        ResumenPicoYPlaca.Motivo motivo = r.motivo();
        return new AvisoPicoYPlacaResponse(
                r.fecha(),
                r.enabled(),
                r.aplica(),
                motivo == null ? null : motivo.name(),
                r.feriado(),
                r.digitos().stream().sorted().toList(),
                r.franjas().stream().map(PicoYPlacaResponse.Franja::desde).toList(),
                r.vehiculos().stream().map(v -> new Vehiculo(v.id(), v.placa())).toList());
    }
}
