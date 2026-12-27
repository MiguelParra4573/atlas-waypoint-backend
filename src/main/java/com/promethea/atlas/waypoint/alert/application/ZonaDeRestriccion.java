package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: la geocerca elegida como perímetro. La geometría es de fleet. Una geocerca
 * desactivada o inexistente no es zona: no está activa ni contiene nada.
 */
public interface ZonaDeRestriccion {

    Mono<Boolean> activa(UUID geofenceId);

    /** El nombre de la geocerca si contiene el punto; vacío si no. */
    Mono<String> zonaQueContiene(UUID geofenceId, PuntoGeo punto);
}
