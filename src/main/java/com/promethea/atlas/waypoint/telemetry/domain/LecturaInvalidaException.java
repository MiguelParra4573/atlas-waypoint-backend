package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** La lectura que mandó un dispositivo por HTTP es imposible o está incompleta: 422. */
public class LecturaInvalidaException extends BusinessRuleException {

    private static final long serialVersionUID = 1L;

    private final @Nullable String identificador;

    public LecturaInvalidaException(String message) {
        super(message);
        this.identificador = null;
    }

    private LecturaInvalidaException(String message, String identificador) {
        super(message);
        this.identificador = identificador;
    }

    /** La misma falla, sabiendo ya qué dispositivo mandó la lectura. */
    public LecturaInvalidaException delDispositivo(String id) {
        return new LecturaInvalidaException(Objects.requireNonNull(getMessage()), id);
    }

    /** El identificador que mandó el dispositivo, si se alcanzó a leer. */
    public @Nullable String identificador() {
        return identificador;
    }
}
