package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import com.promethea.atlas.waypoint.kpi.application.HistorialDeMovimiento;
import com.promethea.atlas.waypoint.kpi.domain.MuestraDePosicion;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Las posiciones del rango, de toda la flota, leídas de {@code position}. */
@Component
public class HistorialDeMovimientoAdapter implements HistorialDeMovimiento {

    private static final String SQL =
            """
            SELECT vehicle_id, ts, lat, lon, speed_kmh FROM position
            WHERE ts >= :desde AND ts < :hasta
            ORDER BY vehicle_id, ts
            """;

    private final DatabaseClient db;

    public HistorialDeMovimientoAdapter(DatabaseClient db) {
        this.db = db;
    }

    /**
     * El largo del rango lo acota {@code waypoint.kpis.rango-maximo} (G-WPT-043); la retención de
     * {@code position} sigue sin decidir (G-WPT-008).
     */
    @Override
    public Flux<MuestraDePosicion> muestras(RangoDeKpis rango) {
        return db.sql(SQL)
                .bind("desde", rango.desde())
                .bind("hasta", rango.hasta())
                .map(
                        (fila, meta) -> {
                            BigDecimal velocidad = fila.get("speed_kmh", BigDecimal.class);
                            return new MuestraDePosicion(
                                    Objects.requireNonNull(fila.get("vehicle_id", UUID.class)),
                                    Objects.requireNonNull(fila.get("ts", OffsetDateTime.class)),
                                    Objects.requireNonNull(fila.get("lat", BigDecimal.class))
                                            .doubleValue(),
                                    Objects.requireNonNull(fila.get("lon", BigDecimal.class))
                                            .doubleValue(),
                                    velocidad == null ? null : velocidad.doubleValue());
                        })
                .all();
    }
}
