package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/**
 * Solo se reconoce una alerta {@code ACTIVE}: una ya reconocida conserva al primer operador, y una
 * resuelta es terminal. Sale como 409 (código asumido, V-WPT-06).
 */
public class AlertNotActiveException extends ConflictException {
    public AlertNotActiveException(UUID id, AlertStatus estado) {
        super(motivo(estado), id);
    }

    private static String motivo(AlertStatus estado) {
        return switch (estado) {
            case ACKNOWLEDGED -> "Esta alerta ya fue reconocida.";
            case RESOLVED -> "Esta alerta ya está resuelta y no hace falta reconocerla.";
            case ACTIVE ->
                    "No se pudo reconocer la alerta. Actualiza la lista e inténtalo de nuevo.";
        };
    }
}
