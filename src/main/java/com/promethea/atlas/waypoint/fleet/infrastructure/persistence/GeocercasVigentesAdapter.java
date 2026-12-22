package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.application.GeocercasVigentesStore;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Adaptador de {@link GeocercasVigentesStore}: una consulta con las asignadas y las globales. */
@Component
public class GeocercasVigentesAdapter implements GeocercasVigentesStore {

    private final R2dbcEntityTemplate template;

    public GeocercasVigentesAdapter(R2dbcEntityTemplate template) {
        this.template = template;
    }

    @Override
    public Flux<Geofence> vigentesPara(UUID vehicleId) {
        return template.getDatabaseClient()
                .sql(
                        """
                        SELECT g.* FROM geofence g
                        WHERE g.active AND (g.fleet_wide OR EXISTS (
                            SELECT 1 FROM vehicle_geofence vg
                            WHERE vg.geofence_id = g.id AND vg.vehicle_id = :vehiculo))
                        """)
                .bind("vehiculo", vehicleId)
                .map((fila, meta) -> template.getConverter().read(Geofence.class, fila, meta))
                .all();
    }
}
