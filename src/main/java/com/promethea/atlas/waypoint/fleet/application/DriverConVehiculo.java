package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Driver;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Un conductor con su vehículo asignado vigente; ambos nulos si no tiene ninguno. */
public record DriverConVehiculo(Driver driver, @Nullable UUID vehicleId, @Nullable String plate) {}
