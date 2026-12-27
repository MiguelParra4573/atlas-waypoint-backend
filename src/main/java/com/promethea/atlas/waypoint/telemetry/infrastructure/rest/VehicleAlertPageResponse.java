package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.telemetry.application.AlertaDelVehiculo;
import java.util.List;

/** Una página de {@code GET /vehicles/{id}/alerts}, cuando se pide con {@code page} o size. */
public record VehicleAlertPageResponse(
        List<VehicleAlertResponse> items, int page, int size, long total) {

    public static VehicleAlertPageResponse desde(PagedResult<AlertaDelVehiculo> resultado) {
        return new VehicleAlertPageResponse(
                resultado.items().stream().map(VehicleAlertResponse::desde).toList(),
                resultado.page(),
                resultado.size(),
                resultado.total());
    }
}
