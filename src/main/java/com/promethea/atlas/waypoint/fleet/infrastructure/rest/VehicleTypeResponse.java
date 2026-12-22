package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.VehicleType;

public record VehicleTypeResponse(String code, String name, boolean active) {

    public static VehicleTypeResponse desde(VehicleType tipo) {
        return new VehicleTypeResponse(tipo.code(), tipo.name(), tipo.active());
    }
}
