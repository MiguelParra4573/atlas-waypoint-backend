package com.promethea.atlas.waypoint.common.observabilidad;

import org.jspecify.annotations.Nullable;

/**
 * El identificador que sigue a una petición, o a una posición, por todos los logs (P17, regla 4).
 */
public final class CorrelationId {

    /** Cabecera HTTP de entrada y de salida. */
    public static final String CABECERA_HTTP = "X-Correlation-Id";

    /** Cabecera de los mensajes de Kafka. La ponen el simulador (P08) y la lee la ingesta (P09). */
    public static final String CABECERA_KAFKA = "correlationId";

    /** Clave en el contexto de Reactor y en el MDC del log: {@code %X{correlationId}}. */
    public static final String CLAVE = "correlationId";

    private CorrelationId() {}

    /**
     * Indica si el valor sirve como correlationId: de 1 a 64 letras, dígitos o guiones. Se valida
     * porque viene del cliente y termina en cada línea de log.
     */
    public static boolean esValido(@Nullable String valor) {
        return valor != null && valor.matches("[A-Za-z0-9-]{1,64}");
    }
}
