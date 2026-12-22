package com.promethea.atlas.waypoint.delivery.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades de P13.
 *
 * @param barridoVencidas cada cuánto el barrido marca DELAYED las entregas cuya ventana venció
 *     (G-WPT-024)
 * @param barridoActivo si el barrido corre; las pruebas lo apagan
 */
@ConfigurationProperties("waypoint.entregas")
public record EntregasProperties(Duration barridoVencidas, boolean barridoActivo) {}
