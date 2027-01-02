package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.ConductorActual;
import com.promethea.atlas.waypoint.telemetry.application.EntregaActual;
import com.promethea.atlas.waypoint.telemetry.application.ExencionDeFicha;
import com.promethea.atlas.waypoint.telemetry.application.FichaDeVehiculo;
import com.promethea.atlas.waypoint.telemetry.application.FichasDeVehiculos;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Una consulta que junta {@code vehicle} con su entrega activa y su conductor actual. Los dos
 * {@code LEFT JOIN} evitan que un vehículo sin entrega o sin conductor desaparezca (criterio 6). La
 * entrega activa es una suelta: los paquetes se ven en su jornada.
 */
@Component
public class FichasDeVehiculosAdapter implements FichasDeVehiculos {

    private final DatabaseClient db;

    public FichasDeVehiculosAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<FichaDeVehiculo> buscar(UUID vehicleId) {
        return db.sql(
                        """
                        SELECT v.id, v.plate, v.type, t.name AS type_name, v.capacity_kg, v.status,
                               v.pico_placa_motivo, v.pico_placa_exento_hasta,
                               d.id AS delivery_id, d.status AS delivery_status,
                               d.planned_start, d.planned_end,
                               r.id AS driver_id, r.full_name, a.started_at AS driver_since
                        FROM vehicle v
                        JOIN vehicle_type t ON t.code = v.type
                        LEFT JOIN delivery d ON d.vehicle_id = v.id
                            AND d.package_code IS NULL
                            AND d.status IN ('PENDING', 'IN_TRANSIT', 'DELAYED')
                        LEFT JOIN driver_assignment a ON a.vehicle_id = v.id AND a.ended_at IS NULL
                        LEFT JOIN driver r ON r.id = a.driver_id
                        WHERE v.id = :id
                        ORDER BY d.planned_start
                        LIMIT 1
                        """)
                .bind("id", vehicleId)
                .map(
                        fila -> {
                            UUID deliveryId = fila.get("delivery_id", UUID.class);
                            EntregaActual entrega =
                                    deliveryId == null
                                            ? null
                                            : new EntregaActual(
                                                    deliveryId,
                                                    fila.get("delivery_status", String.class),
                                                    fila.get("planned_start", OffsetDateTime.class),
                                                    fila.get("planned_end", OffsetDateTime.class));
                            Integer capacidad = fila.get("capacity_kg", Integer.class);
                            UUID driverId = fila.get("driver_id", UUID.class);
                            ConductorActual conductor =
                                    driverId == null
                                            ? null
                                            : new ConductorActual(
                                                    driverId,
                                                    fila.get("full_name", String.class),
                                                    fila.get("driver_since", OffsetDateTime.class));
                            // La base solo admite motivo si el vehículo está exento.
                            String motivo = fila.get("pico_placa_motivo", String.class);
                            ExencionDeFicha exencion =
                                    motivo == null
                                            ? null
                                            : new ExencionDeFicha(
                                                    motivo,
                                                    fila.get(
                                                            "pico_placa_exento_hasta",
                                                            LocalDate.class));
                            return new FichaDeVehiculo(
                                    fila.get("id", UUID.class),
                                    fila.get("plate", String.class),
                                    fila.get("type", String.class),
                                    fila.get("type_name", String.class),
                                    capacidad == null ? null : BigDecimal.valueOf(capacidad),
                                    fila.get("status", String.class),
                                    entrega,
                                    conductor,
                                    exencion);
                        })
                .one();
    }
}
