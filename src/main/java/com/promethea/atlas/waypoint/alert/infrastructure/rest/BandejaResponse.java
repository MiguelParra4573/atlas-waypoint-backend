package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.BandejaDeAlertas;
import java.util.List;

/**
 * Una página de {@code GET /alerts/inbox}. {@code total} cuenta vehículos; {@code openAlerts} y
 * {@code unacknowledgedAlerts}, las alertas de toda la consulta filtrada.
 */
public record BandejaResponse(
        List<VehiculoEnBandejaResponse> items,
        int page,
        int size,
        long total,
        long openAlerts,
        long unacknowledgedAlerts) {

    public static BandejaResponse desde(BandejaDeAlertas.Contenido contenido) {
        return new BandejaResponse(
                contenido.vehiculos().items().stream()
                        .map(VehiculoEnBandejaResponse::desde)
                        .toList(),
                contenido.vehiculos().page(),
                contenido.vehiculos().size(),
                contenido.vehiculos().total(),
                contenido.alertasAbiertas(),
                contenido.alertasSinReconocer());
    }
}
