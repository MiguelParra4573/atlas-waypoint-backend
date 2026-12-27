package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.application.DriverAssignmentStore;
import com.promethea.atlas.waypoint.fleet.application.VehiculoAsignado;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import com.promethea.atlas.waypoint.fleet.domain.InvalidAssignmentPeriodException;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class DriverAssignmentStoreAdapter implements DriverAssignmentStore {

    private final DriverAssignmentRepository driverAssignmentRepository;
    private final DatabaseClient client;

    public DriverAssignmentStoreAdapter(
            DriverAssignmentRepository driverAssignmentRepository, DatabaseClient client) {
        this.driverAssignmentRepository = driverAssignmentRepository;
        this.client = client;
    }

    @Override
    public Mono<DriverAssignment> guardar(DriverAssignment asignacion) {
        return driverAssignmentRepository
                .save(asignacion)
                .onErrorMap(
                        e -> {
                            if (e instanceof DataIntegrityViolationException
                                    && e.getMessage() != null
                                    && e.getMessage().contains("ck_driver_assignment_period")) {
                                return new InvalidAssignmentPeriodException(
                                        "El fin de la asignación debe ser posterior al inicio.");
                            }
                            return e;
                        });
    }

    @Override
    public Mono<DriverAssignment> vigenteDelConductor(UUID driverId) {
        return driverAssignmentRepository.findByDriverIdAndEndedAtIsNull(driverId);
    }

    @Override
    public Mono<DriverAssignment> vigenteDelVehiculo(UUID vehicleId) {
        return driverAssignmentRepository.findByVehicleIdAndEndedAtIsNull(vehicleId);
    }

    @Override
    public Flux<VehiculoAsignado> vehiculosVigentesDe(Collection<UUID> driverIds) {
        if (driverIds.isEmpty()) {
            return Flux.empty();
        }
        return client.sql(
                        """
                        SELECT da.driver_id, da.vehicle_id, v.plate
                        FROM driver_assignment da
                        JOIN vehicle v ON v.id = da.vehicle_id
                        WHERE da.ended_at IS NULL AND da.driver_id IN (:ids)
                        """)
                .bind("ids", driverIds)
                .map(
                        fila ->
                                new VehiculoAsignado(
                                        Objects.requireNonNull(fila.get("driver_id", UUID.class)),
                                        Objects.requireNonNull(fila.get("vehicle_id", UUID.class)),
                                        Objects.requireNonNull(fila.get("plate", String.class))))
                .all();
    }

    @Override
    public Mono<DriverAssignment> vigenteEn(UUID vehicleId, OffsetDateTime momento) {
        return driverAssignmentRepository.findVigenteEn(vehicleId, momento);
    }
}
