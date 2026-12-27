package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

/**
 * El vehículo del detalle no existe (P12). Sale como 404 por {@code ProblemDetailsHandler}. No es
 * {@link VehiculoDesconocidoException}, que es de la ingesta y manda el mensaje al DLT.
 */
public class VehiculoInexistenteException extends NotFoundException {

    public VehiculoInexistenteException(UUID vehicleId) {
        super("Este vehículo no existe o fue eliminado.", vehicleId);
    }
}
