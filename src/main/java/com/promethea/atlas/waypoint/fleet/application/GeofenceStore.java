package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface GeofenceStore {
    Mono<Geofence> guardar(Geofence geocerca);

    Mono<Geofence> buscarPorId(UUID id);

    Mono<Boolean> existeNombre(String name);

    Flux<Geofence> listar(PageParams pagina);

    Mono<Long> contar();

    Mono<Void> asignar(UUID vehicleId, UUID geofenceId);
}
