package com.promethea.atlas.waypoint.telemetry.domain;

import java.util.UUID;

/**
 * La lectura es de un vehículo que no existe en {@code vehicle}. Irrecuperable, como {@link
 * MensajeInvalidoException}: va a {@code telemetry.dlt} sin reintento.
 */
public class VehiculoDesconocidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public VehiculoDesconocidoException(UUID vehicleId) {
        super("No existe el vehículo " + vehicleId);
    }
}
