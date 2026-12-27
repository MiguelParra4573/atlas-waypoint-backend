package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.ZonaDeRestriccion;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.fleet.application.PuntoEnGeocerca;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Adaptador de {@link ZonaDeRestriccion} sobre fleet. */
@Component
public class ZonaDeRestriccionAdapter implements ZonaDeRestriccion {

    private final PuntoEnGeocerca geocercas;

    public ZonaDeRestriccionAdapter(PuntoEnGeocerca geocercas) {
        this.geocercas = geocercas;
    }

    @Override
    public Mono<Boolean> activa(UUID geofenceId) {
        return geocercas.activa(geofenceId);
    }

    @Override
    public Mono<String> zonaQueContiene(UUID geofenceId, PuntoGeo punto) {
        return geocercas.nombreSiContiene(geofenceId, punto.lat(), punto.lon());
    }
}
