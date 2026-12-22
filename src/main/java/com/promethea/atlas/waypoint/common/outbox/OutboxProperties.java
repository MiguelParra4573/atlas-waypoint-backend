package com.promethea.atlas.waypoint.common.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.outbox.*}.
 *
 * @param activo si el relé arranca; las pruebas sin Kafka lo apagan
 * @param periodo cada cuánto el relé busca filas pendientes
 * @param tamanoLote cuántas filas toma por pasada
 * @param retencion cuánto se conserva una fila ya publicada antes de purgarla
 * @param topicAlertas el topic de las filas {@code ALERT}
 * @param topicEntregas el topic de las filas {@code DELIVERY}
 */
@ConfigurationProperties("waypoint.outbox")
public record OutboxProperties(
        boolean activo,
        Duration periodo,
        int tamanoLote,
        Duration retencion,
        String topicAlertas,
        String topicEntregas) {

    /** El topic de un tipo de agregado. */
    public String topicDe(String aggregateType) {
        return switch (aggregateType) {
            case OutboxMensaje.ALERT -> topicAlertas;
            case OutboxMensaje.DELIVERY -> topicEntregas;
            default -> throw new IllegalArgumentException("Tipo de agregado: " + aggregateType);
        };
    }
}
