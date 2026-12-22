package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** {@code vehicleId} es nulo si el dispositivo está libre. */
public record GpsDeviceResponse(
        UUID id, String imei, String model, @Nullable UUID vehicleId, boolean active) {

    public static GpsDeviceResponse desde(GpsDevice d) {
        return new GpsDeviceResponse(d.id(), d.imei(), d.model(), d.vehicleId(), d.active());
    }
}
