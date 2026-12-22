package com.promethea.atlas.waypoint.alert.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Las propiedades {@code waypoint.alertas.sin-senal.*} del barrido de {@code NO_SIGNAL}
 * (G-WPT-036). El umbral de silencio lo edita P18 en {@link ReglasDeAlerta}.
 *
 * @param activo si el barrido arranca con la app; las pruebas de integración lo apagan
 * @param barrido cada cuánto se revisa la flota
 */
@ConfigurationProperties("waypoint.alertas.sin-senal")
public record SinSenalProperties(
        @DefaultValue("true") boolean activo, @DefaultValue("30s") Duration barrido) {}
