package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.IdentidadDeVehiculo;
import com.promethea.atlas.waypoint.telemetry.application.IdentidadesDeVehiculos;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Placa y estado de cada fila de {@code vehicle}, leídos por SQL. */
@Component
public class IdentidadesDeVehiculosAdapter implements IdentidadesDeVehiculos {

    private final DatabaseClient db;

    public IdentidadesDeVehiculosAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Flux<IdentidadDeVehiculo> todas() {
        return db.sql("SELECT id, plate, status FROM vehicle")
                .map(
                        fila ->
                                new IdentidadDeVehiculo(
                                        fila.get("id", UUID.class),
                                        fila.get("plate", String.class),
                                        fila.get("status", String.class)))
                .all();
    }
}
