package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/**
 * Se confirma la entrega con el vehículo fuera del radio del destino, o sin ninguna posición
 * conocida (P13, camino de error 1). Sale como 409. Confirmar fuera del punto con un motivo no
 * existe todavía: no hay columna ni lista de motivos (G-WPT-018).
 */
public class DeliveryOutsideDestinationException extends ConflictException {

    public DeliveryOutsideDestinationException(UUID id) {
        super(
                "El vehículo de la entrega "
                        + id
                        + " no está dentro del radio del destino: confirmar fuera del punto"
                        + " requiere un motivo");
    }
}
