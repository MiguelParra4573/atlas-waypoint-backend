package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: las zonas de las reglas {@code ZONE_ENTRY}, recordadas unos segundos para no
 * consultar la base con cada posición. Una geocerca desactivada o inexistente no contiene nada.
 */
public interface ZonasDeReglas {

    Mono<Boolean> contiene(UUID geofenceId, PuntoGeo punto);

    /** El nombre de la geocerca; vacío si no existe o está desactivada. */
    Mono<String> nombre(UUID geofenceId);
}
