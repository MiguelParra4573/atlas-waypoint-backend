package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.BandejaDeAlertas;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Un vehículo de {@code GET /alerts/inbox} con sus alertas abiertas. */
public record VehiculoEnBandejaResponse(
        UUID vehicleId,
        String plate,
        String vehicleStatus,
        @Nullable String driverName,
        String maxSeverity,
        int openCount,
        int unacknowledgedCount,
        OffsetDateTime lastTriggeredAt,
        List<AlertResponse> alerts) {

    public static VehiculoEnBandejaResponse desde(BandejaDeAlertas.Vehiculo vehiculo) {
        return new VehiculoEnBandejaResponse(
                vehiculo.vehicleId(),
                vehiculo.plate(),
                vehiculo.vehicleStatus(),
                vehiculo.driverName(),
                vehiculo.gravedadMaxima().name(),
                vehiculo.alertas().size(),
                vehiculo.sinReconocer(),
                vehiculo.ultimoDisparo(),
                vehiculo.alertas().stream().map(AlertResponse::desde).toList());
    }
}
