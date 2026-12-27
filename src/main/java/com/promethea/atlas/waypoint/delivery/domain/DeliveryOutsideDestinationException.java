package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/**
 * Se confirma la entrega con el vehículo fuera del radio del destino, o sin ninguna posición
 * conocida (P13, camino de error 1). Sale como 409. Decidido (G-WPT-018): confirmar fuera del radio
 * no admite motivo, siempre 409; no hay columna ni lista de motivos.
 */
public class DeliveryOutsideDestinationException extends ConflictException {

    public DeliveryOutsideDestinationException(UUID id) {
        super(
                "El vehículo todavía no está en el destino. Para confirmar la entrega fuera del"
                        + " punto, indica el motivo.",
                id);
    }
}
