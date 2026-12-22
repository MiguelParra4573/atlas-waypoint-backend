package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DriverAssignmentStore {

    Mono<DriverAssignment> guardar(DriverAssignment asignacion);

    Mono<DriverAssignment> vigenteDelConductor(UUID driverId);

    Mono<DriverAssignment> vigenteDelVehiculo(UUID vehicleId);

    Mono<DriverAssignment> vigenteEn(UUID vehicleId, OffsetDateTime momento);

    /** Vehículo vigente de cada conductor de la lista; los que no tienen asignación no salen. */
    Flux<VehiculoAsignado> vehiculosVigentesDe(Collection<UUID> driverIds);
}
