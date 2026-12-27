package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/**
 * Se confirma la entrega de algo que no está en camino (P13, camino de error 3). Sale como 409: el
 * código lo asume el catálogo (V-WPT-06). Cubre {@code DELIVERED}, que es terminal, y {@code
 * PENDING}, que todavía no salió.
 */
public class DeliveryNotConfirmableException extends ConflictException {

    public DeliveryNotConfirmableException(UUID id, DeliveryStatus estado) {
        super(
                "Solo se puede confirmar una entrega en tránsito o retrasada. Esta entrega está "
                        + NombresDeEstado.de(estado)
                        + ".",
                id);
    }
}
