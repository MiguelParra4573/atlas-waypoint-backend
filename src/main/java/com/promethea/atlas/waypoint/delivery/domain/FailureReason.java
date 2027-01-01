package com.promethea.atlas.waypoint.delivery.domain;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/** Por qué una entrega terminó como {@code NOT_DELIVERED}. */
public enum FailureReason {
    RECIPIENT_ABSENT,
    WRONG_ADDRESS,
    REJECTED,
    DAMAGED,
    NO_TIME,
    /** Lo pone el sistema cuando el paquete no se cargó en el vehículo: nadie lo declara. */
    NOT_LOADED;

    /** El motivo que una persona puede declarar: cualquiera menos {@link #NOT_LOADED}. */
    public static FailureReason declarado(@Nullable String nombre) {
        return Arrays.stream(values())
                .filter(motivo -> motivo != NOT_LOADED && motivo.name().equals(nombre))
                .findFirst()
                .orElseThrow(InvalidFailureReasonException::new);
    }
}
