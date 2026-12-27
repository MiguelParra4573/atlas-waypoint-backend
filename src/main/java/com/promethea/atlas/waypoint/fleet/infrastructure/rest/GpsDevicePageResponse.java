package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.application.EstadoDeConexion;
import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import java.util.List;
import java.util.Map;

public record GpsDevicePageResponse(List<GpsDeviceResponse> items, int page, int size, long total) {

    /**
     * Arma la página con el estado de conexión de cada dispositivo.
     *
     * @param estados el estado de conexión por IMEI; los que no tienen datos pueden faltar
     */
    public static GpsDevicePageResponse desde(
            PagedResult<GpsDevice> result, Map<String, EstadoDeConexion> estados) {
        return new GpsDevicePageResponse(
                result.items().stream()
                        .map(
                                d ->
                                        GpsDeviceResponse.desde(
                                                d,
                                                estados.getOrDefault(
                                                        d.imei(), EstadoDeConexion.SIN_DATOS)))
                        .toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
