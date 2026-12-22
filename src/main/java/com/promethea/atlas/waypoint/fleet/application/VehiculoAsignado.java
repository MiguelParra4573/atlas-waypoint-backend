package com.promethea.atlas.waypoint.fleet.application;

import java.util.UUID;

/** El vehículo que un conductor tiene asignado ahora, con la placa para mostrarlo. */
public record VehiculoAsignado(UUID driverId, UUID vehicleId, String plate) {}
