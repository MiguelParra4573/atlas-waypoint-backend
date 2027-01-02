package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.EntregaVigilada;
import com.promethea.atlas.waypoint.alert.application.EntregasVigiladas;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.PuntoDeEntrega;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link EntregasVigiladas}: dos consultas sobre {@code delivery} y {@code location}.
 * SQL directo y no las clases de delivery, porque alert no puede importar su dominio
 * (ArquitecturaTests) y solo hacen falta cuatro columnas.
 */
@Component
public class EntregasVigiladasAdapter implements EntregasVigiladas {

    /**
     * Medio lado del recuadro, en grados de latitud: 5 km, el radio máximo que admite un punto, con
     * un grado de 111 km.
     */
    private static final double ALCANCE = 5.0 / 111;

    private final DatabaseClient db;

    public EntregasVigiladasAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<EntregaVigilada> activaDe(UUID vehicleId) {
        return db.sql(
                        """
                        SELECT id, planned_end, status FROM delivery
                        WHERE vehicle_id = :vehiculo AND package_code IS NULL
                          AND status IN ('IN_TRANSIT', 'DELAYED')
                        ORDER BY planned_end LIMIT 1
                        """)
                .bind("vehiculo", vehicleId)
                .map(
                        fila ->
                                new EntregaVigilada(
                                        fila.get("id", UUID.class),
                                        fila.get("planned_end", OffsetDateTime.class),
                                        "DELIVERED".equals(fila.get("status", String.class))))
                .one();
    }

    @Override
    public Flux<PuntoDeEntrega> puntosCercanos(PosicionEvaluada posicion) {
        // Un grado de longitud mide menos cuanto más lejos del ecuador.
        double alcanceLon = ALCANCE / Math.cos(Math.toRadians(posicion.lat()));
        return db.sql(
                        """
                        SELECT l.lat, l.lon, l.radius_m FROM location l
                        WHERE l.active
                          AND l.lat BETWEEN :sur AND :norte AND l.lon BETWEEN :oeste AND :este
                          AND (l.reusable OR EXISTS (
                            SELECT 1 FROM workday_stop s JOIN workday w ON w.id = s.workday_id
                            WHERE s.location_id = l.id AND w.vehicle_id = :vehiculo
                              AND w.work_date = :fecha
                              AND w.status IN ('CONFIRMED', 'IN_PROGRESS', 'CLOSED')))
                        """)
                // Como BigDecimal: con double, Postgres convierte la columna y no usa el índice.
                .bind("sur", BigDecimal.valueOf(posicion.lat() - ALCANCE))
                .bind("norte", BigDecimal.valueOf(posicion.lat() + ALCANCE))
                .bind("oeste", BigDecimal.valueOf(posicion.lon() - alcanceLon))
                .bind("este", BigDecimal.valueOf(posicion.lon() + alcanceLon))
                .bind("vehiculo", posicion.vehicleId())
                .bind("fecha", posicion.ts().atZoneSameInstant(Feriado.ZONA).toLocalDate())
                .map(
                        fila ->
                                new PuntoDeEntrega(
                                        new PuntoGeo(
                                                fila.get("lat", BigDecimal.class).doubleValue(),
                                                fila.get("lon", BigDecimal.class).doubleValue()),
                                        fila.get("radius_m", Integer.class)))
                .all();
    }
}
