package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.application.PosicionesConSenal;
import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import io.r2dbc.spi.Readable;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Objects;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * Adaptador de {@link PosicionesConSenal}: la última posición del histórico de cada vehículo, si no
 * es más vieja que la vida de {@code vehicle:{id}:last} ({@code
 * waypoint.telemetry.ttl-ultima-posicion}). Es el mismo plazo tras el que la Torre lo marca «sin
 * señal». Se lee el histórico en una consulta y no Redis, que pediría una lectura por vehículo.
 */
@Component
public class PosicionesConSenalAdapter implements PosicionesConSenal {

    private final DatabaseClient db;
    private final TelemetriaProperties propiedades;
    private final Clock reloj;

    public PosicionesConSenalAdapter(
            DatabaseClient db, TelemetriaProperties propiedades, Clock reloj) {
        this.db = db;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Override
    public Flux<Posicion> deLaFlota() {
        return Flux.defer(
                () ->
                        db.sql(
                                        """
                                        SELECT u.lat, u.lon
                                        FROM vehicle v
                                        CROSS JOIN LATERAL (
                                            SELECT p.lat, p.lon FROM position p
                                            WHERE p.vehicle_id = v.id AND p.ts >= :desde
                                            ORDER BY p.ts DESC LIMIT 1) u
                                        WHERE v.status <> 'DECOMMISSIONED'
                                        """)
                                .bind(
                                        "desde",
                                        OffsetDateTime.now(reloj)
                                                .minus(propiedades.ttlUltimaPosicion()))
                                .map(
                                        fila ->
                                                new Posicion(
                                                        coordenada(fila, "lat"),
                                                        coordenada(fila, "lon")))
                                .all());
    }

    private static double coordenada(Readable fila, String columna) {
        return Objects.requireNonNull(fila.get(columna, BigDecimal.class)).doubleValue();
    }
}
