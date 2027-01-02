package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/**
 * Se cierra, confirmando o como no entregada, algo que no está en camino (P13, camino de error 3).
 * Sale como 409: el código lo asume el catálogo (V-WPT-06). Cubre los estados terminales y {@code
 * PENDING}, que todavía no salió.
 */
public class DeliveryNotConfirmableException extends ConflictException {

    public DeliveryNotConfirmableException(UUID id, DeliveryStatus estado) {
        this("confirmar", id, estado);
    }

    private DeliveryNotConfirmableException(String accion, UUID id, DeliveryStatus estado) {
        super(
                "Solo se puede "
                        + accion
                        + " una entrega en tránsito o retrasada. Esta entrega está "
                        + NombresDeEstado.de(estado)
                        + ".",
                id);
    }

    /** El mismo rechazo cuando lo que se intentaba era registrar que no se entregó. */
    public static DeliveryNotConfirmableException alNoEntregar(UUID id, DeliveryStatus estado) {
        return new DeliveryNotConfirmableException("marcar como no entregada", id, estado);
    }
}
