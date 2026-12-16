package com.promethea.atlas.waypoint.telemetry.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.telemetry.*}.
 *
 * @param tamanoLote cuántas posiciones junta un lote antes de escribirse
 * @param ventanaLote cuánto espera un lote incompleto antes de escribirse igual
 * @param ttlUltimaPosicion cuánto vive {@code vehicle:{id}:last} en Redis sin una posición nueva
 */
@ConfigurationProperties("waypoint.telemetry")
public record TelemetriaProperties(
        String topic,
        String topicDlt,
        int tamanoLote,
        Duration ventanaLote,
        Duration ttlUltimaPosicion) {}
