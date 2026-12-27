package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: la geocerca elegida como perímetro. La geometría es de fleet. Una geocerca
 * desactivada o inexistente no es zona: las dos preguntas responden false.
 */
public interface ZonaDeRestriccion {

    Mono<Boolean> activa(UUID geofenceId);

    Mono<Boolean> contiene(UUID geofenceId, PuntoGeo punto);
}
