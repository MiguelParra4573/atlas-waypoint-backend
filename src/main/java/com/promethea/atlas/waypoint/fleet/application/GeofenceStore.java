package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface GeofenceStore {
    Mono<Geofence> guardar(Geofence geocerca);

    Mono<Geofence> buscarPorId(UUID id);

    Mono<Boolean> existeNombre(String name);

    Mono<Boolean> existeNombreDeOtra(String name, UUID id);

    /** Por nombre; {@code proposito} nulo no filtra. */
    Flux<Geofence> listar(PageParams pagina, @Nullable GeofencePurpose proposito);

    Mono<Long> contar(@Nullable GeofencePurpose proposito);

    Mono<Void> asignar(UUID vehicleId, UUID geofenceId);

    /** Idempotente: quitar una asignación que no existe no falla. */
    Mono<Void> desasignar(UUID vehicleId, UUID geofenceId);
}
