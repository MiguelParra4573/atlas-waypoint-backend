package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.Objects;

public final class VehicleMapper {

    private VehicleMapper() {}

    public static Vehicle aDominio(VehicleRow vehicleRow) {
        AuditInfo auditInfo =
                new AuditInfo(
                        vehicleRow.createdAt(),
                        vehicleRow.createdBy(),
                        vehicleRow.updatedAt(),
                        vehicleRow.updatedBy());

        return Vehicle.reconstituir(
                Objects.requireNonNull(vehicleRow.id(), "Una fila leída siempre tiene id"),
                vehicleRow.plate(),
                vehicleRow.type(),
                vehicleRow.capacityKg(),
                vehicleRow.status(),
                auditInfo);
    }

    public static VehicleRow aFila(Vehicle vehiculo) {
        AuditInfo auditInfo = vehiculo.auditoria();

        return new VehicleRow(
                vehiculo.id(),
                vehiculo.plate(),
                vehiculo.type(),
                vehiculo.capacityKg(),
                vehiculo.status(),
                auditInfo.createdAt(),
                auditInfo.createdBy(),
                auditInfo.updatedBy(),
                auditInfo.updatedAt());
    }
}
