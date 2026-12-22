package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: dónde está un vehículo respecto de sus geocercas. La geometría es de fleet;
 * alert solo pregunta.
 */
public interface ZonasDelVehiculo {

    /** Siempre un valor: sin geocercas, {@code tieneZonas} en false. */
    Mono<SituacionEnZona> situacion(UUID vehicleId, PuntoGeo punto);
}
