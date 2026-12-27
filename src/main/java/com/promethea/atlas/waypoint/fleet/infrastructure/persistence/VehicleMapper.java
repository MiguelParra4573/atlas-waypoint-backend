package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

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
                auditInfo,
                exencionDe(vehicleRow));
    }

    private static @Nullable ExencionPicoPlaca exencionDe(VehicleRow fila) {
        String motivo = fila.picoPlacaMotivo();
        return fila.picoPlacaExento() && motivo != null
                ? new ExencionPicoPlaca(motivo, fila.picoPlacaExentoHasta())
                : null;
    }

    public static VehicleRow aFila(Vehicle vehiculo) {
        AuditInfo auditInfo = vehiculo.auditoria();
        ExencionPicoPlaca exencion = vehiculo.exencion();

        return new VehicleRow(
                vehiculo.id(),
                vehiculo.plate(),
                vehiculo.type(),
                vehiculo.capacityKg(),
                vehiculo.status(),
                exencion != null,
                exencion == null ? null : exencion.reason(),
                exencion == null ? null : exencion.validUntil(),
                auditInfo.createdAt(),
                auditInfo.createdBy(),
                auditInfo.updatedBy(),
                auditInfo.updatedAt());
    }
}
