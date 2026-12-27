package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo que fleet cuenta de un vehículo a otros módulos, sin que tengan que conocer su dominio.
 *
 * @param operativo false si está dado de baja
 * @param exencion la exención de pico y placa, vigente o no; se pregunta con {@link #exentoEn}
 */
public record VehiculoDeFlota(
        UUID id,
        String plate,
        String type,
        boolean operativo,
        @Nullable ExencionPicoPlaca exencion) {

    static VehiculoDeFlota de(Vehicle vehiculo) {
        return new VehiculoDeFlota(
                Objects.requireNonNull(vehiculo.id(), "el vehículo debe estar guardado"),
                vehiculo.plate(),
                vehiculo.type(),
                vehiculo.status() != VehicleStatus.DECOMMISSIONED,
                vehiculo.exencion());
    }

    /** Si tiene una exención de pico y placa que vale ese día. */
    public boolean exentoEn(LocalDate fecha) {
        return exencion != null && exencion.vigenteEn(fecha);
    }
}
