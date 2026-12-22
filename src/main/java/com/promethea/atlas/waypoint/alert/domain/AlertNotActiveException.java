package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/**
 * Solo se reconoce una alerta {@code ACTIVE}: una ya reconocida conserva al primer operador, y una
 * resuelta es terminal. Sale como 409 (código asumido, V-WPT-06).
 */
public class AlertNotActiveException extends ConflictException {
    public AlertNotActiveException(UUID id, AlertStatus estado) {
        super("La alerta " + id + " no se puede reconocer: está " + estado);
    }
}
