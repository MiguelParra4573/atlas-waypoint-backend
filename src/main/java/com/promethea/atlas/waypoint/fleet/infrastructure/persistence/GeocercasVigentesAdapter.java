package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.application.GeocercaVigente;
import com.promethea.atlas.waypoint.fleet.application.GeocercasVigentesStore;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link GeocercasVigentesStore}: una consulta de geocercas y otra de asignaciones.
 */
@Component
public class GeocercasVigentesAdapter implements GeocercasVigentesStore {

    private final R2dbcEntityTemplate template;

    public GeocercasVigentesAdapter(R2dbcEntityTemplate template) {
        this.template = template;
    }

    @Override
    public Flux<GeocercaVigente> vigentes() {
        return Mono.zip(activas().collectList(), asignados())
                .flatMapIterable(
                        par ->
                                par.getT1().stream()
                                        .map(
                                                g ->
                                                        new GeocercaVigente(
                                                                g,
                                                                par.getT2()
                                                                        .getOrDefault(
                                                                                Objects
                                                                                        .requireNonNull(
                                                                                                g
                                                                                                        .id()),
                                                                                Set.of())))
                                        .toList());
    }

    private Flux<Geofence> activas() {
        return template.getDatabaseClient()
                .sql("SELECT * FROM geofence WHERE active")
                .map((fila, meta) -> template.getConverter().read(Geofence.class, fila, meta))
                .all();
    }

    private Mono<Map<UUID, Set<UUID>>> asignados() {
        return template.getDatabaseClient()
                .sql(
                        """
                        SELECT vg.geofence_id, vg.vehicle_id
                        FROM vehicle_geofence vg
                        JOIN geofence g ON g.id = vg.geofence_id
                        WHERE g.active AND NOT g.fleet_wide
                        """)
                .map(
                        fila ->
                                Map.entry(
                                        Objects.requireNonNull(fila.get("geofence_id", UUID.class)),
                                        Objects.requireNonNull(fila.get("vehicle_id", UUID.class))))
                .all()
                .collect(
                        Collectors.groupingBy(
                                Map.Entry::getKey,
                                Collectors.mapping(Map.Entry::getValue, Collectors.toSet())));
    }
}
