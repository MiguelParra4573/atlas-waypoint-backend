package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * {@code vehicleId} es nulo si el dispositivo está libre; {@code tieneToken} dice si ya se generó
 * un token de ingesta (el token mismo nunca se devuelve aquí).
 */
public record GpsDeviceResponse(
        UUID id,
        String imei,
        String model,
        @Nullable UUID vehicleId,
        boolean active,
        boolean tieneToken) {

    public static GpsDeviceResponse desde(GpsDevice d) {
        return new GpsDeviceResponse(
                d.id(), d.imei(), d.model(), d.vehicleId(), d.active(), d.tieneToken());
    }
}
