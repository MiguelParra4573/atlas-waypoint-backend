package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface GeofenceRepository extends ReactiveCrudRepository<Geofence, UUID> {

    Mono<Geofence> findByName(String name);

    /** Las que el motor de reglas cachea en Redis; se relee al invalidar la caché. */
    Flux<Geofence> findByActiveTrue();

    Mono<Boolean> existsByName(String name);

    Mono<Boolean> existsByNameAndIdNot(String name, UUID id);

    /** Todas, activas o no, ordenadas por nombre: es el listado de gestión. */
    @Query("SELECT * FROM geofence ORDER BY name LIMIT :size OFFSET :offset")
    Flux<Geofence> findPagina(int size, long offset);

    @Query(
            "SELECT * FROM geofence WHERE purpose = :purpose ORDER BY name"
                    + " LIMIT :size OFFSET :offset")
    Flux<Geofence> findPaginaPorProposito(String purpose, int size, long offset);

    Mono<Long> countByPurpose(GeofencePurpose purpose);
}
