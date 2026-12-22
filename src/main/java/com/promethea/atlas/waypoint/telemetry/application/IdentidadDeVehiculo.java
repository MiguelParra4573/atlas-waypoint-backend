package com.promethea.atlas.waypoint.telemetry.application;

import java.util.UUID;

/** Lo que el mapa necesita para rotular un marcador: la placa y el estado del vehículo. */
public record IdentidadDeVehiculo(UUID vehicleId, String plate, String status) {}
