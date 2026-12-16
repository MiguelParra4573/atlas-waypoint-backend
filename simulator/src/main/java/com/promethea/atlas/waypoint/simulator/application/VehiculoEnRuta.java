package com.promethea.atlas.waypoint.simulator.application;

import com.promethea.atlas.waypoint.simulator.domain.Ruta;
import java.util.UUID;

/** Qué ruta recorre un vehículo. Lo entrega la fuente de la flota. */
public record VehiculoEnRuta(UUID vehicleId, Ruta ruta) {}
