package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto: publica una lectura en {@code telemetry.raw} con el contrato v1 y clave {@code
 * vehicleId}, para que entre por la misma ingesta que el simulador.
 */
public interface PublicadorDeTelemetria {

    /** Vacío cuando el broker confirmó el mensaje. */
    Mono<Void> publicar(UUID vehicleId, LecturaDeDispositivo lectura);
}
