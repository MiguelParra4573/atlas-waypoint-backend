package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.application.DriverAssignmentStore;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import com.promethea.atlas.waypoint.fleet.domain.InvalidAssignmentPeriodException;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class DriverAssignmentStoreAdapter implements DriverAssignmentStore {

    private final DriverAssignmentRepository driverAssignmentRepository;

    public DriverAssignmentStoreAdapter(DriverAssignmentRepository driverAssignmentRepository) {
        this.driverAssignmentRepository = driverAssignmentRepository;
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
                                        "CK driver_assignment_period already exists");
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
    public Mono<DriverAssignment> vigenteEn(UUID vehicleId, OffsetDateTime momento) {
        return driverAssignmentRepository.findVigenteEn(vehicleId, momento);
    }
}
