package com.promethea.atlas.waypoint.alert.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Las propiedades {@code waypoint.alertas.sin-senal.*} del barrido de {@code NO_SIGNAL}
 * (G-WPT-036).
 *
 * @param activo si el barrido arranca con la app; las pruebas de integración lo apagan
 * @param barrido cada cuánto se revisa la flota
 * @param umbral cuánto sin posición convierte a un vehículo operativo en {@code NO_SIGNAL}
 */
@ConfigurationProperties("waypoint.alertas.sin-senal")
public record SinSenalProperties(
        @DefaultValue("true") boolean activo,
        @DefaultValue("30s") Duration barrido,
        @DefaultValue("60s") Duration umbral) {}
