package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.UltimasSenales;
import io.r2dbc.spi.Readable;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * Adaptador de {@link UltimasSenales}: la última posición del histórico de cada vehículo {@code
 * ACTIVE}. Va en telemetry y no en alert porque telemetry ya depende de alert (la ingesta llama al
 * motor de reglas) y lo contrario sería un ciclo. Se lee el histórico y no Redis porque {@code
 * vehicle:{id}:last} caduca justo cuando el vehículo se calla. Un vehículo sin posiciones no sale:
 * sin posición no hay señal que perder.
 */
@Component
public class UltimasSenalesAdapter implements UltimasSenales {

    private final DatabaseClient db;

    public UltimasSenalesAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Flux<UltimaSenal> deVehiculosOperativos() {
        return db.sql(
                        """
                        SELECT v.id, u.ts, u.lat, u.lon
                        FROM vehicle v
                        CROSS JOIN LATERAL (
                            SELECT p.ts, p.lat, p.lon FROM position p
                            WHERE p.vehicle_id = v.id ORDER BY p.ts DESC LIMIT 1) u
                        WHERE v.status = 'ACTIVE'
                        """)
                .map(
                        fila ->
                                new UltimaSenal(
                                        Objects.requireNonNull(fila.get("id", UUID.class)),
                                        Objects.requireNonNull(
                                                fila.get("ts", OffsetDateTime.class)),
                                        coordenada(fila, "lat"),
                                        coordenada(fila, "lon")))
                .all();
    }

    private static double coordenada(Readable fila, String columna) {
        return Objects.requireNonNull(fila.get(columna, BigDecimal.class)).doubleValue();
    }
}
