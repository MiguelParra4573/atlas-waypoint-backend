package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface DriverAssignmentStore {

    Mono<DriverAssignment> guardar(DriverAssignment asignacion);

    Mono<DriverAssignment> vigenteDelConductor(UUID driverId);

    Mono<DriverAssignment> vigenteDelVehiculo(UUID vehicleId);

    Mono<DriverAssignment> vigenteEn(UUID vehicleId, OffsetDateTime momento);
}
