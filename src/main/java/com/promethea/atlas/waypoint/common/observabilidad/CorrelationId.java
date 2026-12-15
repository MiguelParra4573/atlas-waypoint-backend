package com.promethea.atlas.waypoint.common.observabilidad;

/**
 * El identificador que sigue a una petición, o a una posición, por todos los logs (P17, regla 4).
 * Los nombres están escritos; falta la validación.
 */
public final class CorrelationId {

    /** Cabecera HTTP de entrada y de salida. */
    public static final String CABECERA_HTTP = "X-Correlation-Id";

    /** Cabecera de los mensajes de Kafka. La ponen el simulador (P08) y la lee la ingesta (P09). */
    public static final String CABECERA_KAFKA = "correlationId";

    /** Clave en el contexto de Reactor y en el MDC del log: {@code %X{correlationId}}. */
    public static final String CLAVE = "correlationId";

    private CorrelationId() {}

    /*
    ESQUELETO · CorrelationId
    Qué es     Constantes del correlationId y una validación.
    Ya está    Las tres constantes y el constructor privado.
    Orden      1 esValido.
    Terminaste CorrelationIdTests pasa entera. Al terminar, borra este comentario.

    1 · esValido
    Firma     public static boolean esValido(@Nullable String valor)
    Devuelve  true solo si no es nulo, tiene de 1 a 64 caracteres y son letras, dígitos o guiones.
    Pista     valor.matches("[A-Za-z0-9-]{1,64}")
    Por qué   El valor viene del cliente y termina en cada línea de log. Sin validar, alguien
              mandaría un salto de línea y fabricaría líneas falsas en el log. Un UUID pasa.
    */
}
