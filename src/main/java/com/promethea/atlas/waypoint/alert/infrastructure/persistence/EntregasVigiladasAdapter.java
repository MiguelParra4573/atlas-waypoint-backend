package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.EntregaVigilada;
import com.promethea.atlas.waypoint.alert.application.EntregasVigiladas;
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

    private final DatabaseClient db;

    public EntregasVigiladasAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<EntregaVigilada> activaDe(UUID vehicleId) {
        return db.sql(
                        """
                        SELECT id, planned_end, status FROM delivery
                        WHERE vehicle_id = :vehiculo AND status IN ('IN_TRANSIT', 'DELAYED')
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
    public Flux<PuntoDeEntrega> puntosActivos() {
        return db.sql("SELECT lat, lon, radius_m FROM location WHERE active")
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
