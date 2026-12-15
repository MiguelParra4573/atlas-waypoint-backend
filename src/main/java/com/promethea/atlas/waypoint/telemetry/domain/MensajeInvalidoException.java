package com.promethea.atlas.waypoint.telemetry.domain;

/**
 * Un mensaje de {@code telemetry.raw} que no se puede leer: JSON inválido, un campo que falta o una
 * {@code schemaVersion} que esta versión no soporta. Es irrecuperable: reintentarlo no lo arregla,
 * así que va a {@code telemetry.dlt} desde el primer intento.
 */
public class MensajeInvalidoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MensajeInvalidoException(String mensaje) {
        super(mensaje);
    }

    public MensajeInvalidoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
