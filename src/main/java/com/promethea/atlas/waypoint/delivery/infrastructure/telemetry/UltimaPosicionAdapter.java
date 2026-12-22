package com.promethea.atlas.waypoint.delivery.infrastructure.telemetry;

import com.promethea.atlas.waypoint.delivery.application.PosicionDeVehiculo;
import com.promethea.atlas.waypoint.delivery.application.UltimaPosicion;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Lee la posición más reciente de la tabla {@code position} con SQL directo: el repositorio es de
 * telemetry y ArchUnit no deja que delivery lo importe. Cuando la última posición viva en Redis
 * (G-WPT-009), solo cambia este adaptador.
 */
@Component
public class UltimaPosicionAdapter implements UltimaPosicion {

    private final DatabaseClient db;

    public UltimaPosicionAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<PosicionDeVehiculo> de(UUID vehicleId) {
        return db.sql(
                        """
                        SELECT ts, lat, lon FROM position
                        WHERE vehicle_id = :vehicleId
                        ORDER BY ts DESC LIMIT 1
                        """)
                .bind("vehicleId", vehicleId)
                .map(
                        fila ->
                                new PosicionDeVehiculo(
                                        vehicleId,
                                        Objects.requireNonNull(
                                                fila.get("ts", OffsetDateTime.class)),
                                        Objects.requireNonNull(fila.get("lat", Double.class)),
                                        Objects.requireNonNull(fila.get("lon", Double.class))))
                .one();
    }
}
