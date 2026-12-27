package com.promethea.atlas.waypoint.alert.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Las propiedades {@code waypoint.alertas.reglas-propias.*} del barrido que cierra las alertas de
 * zona y fuera de horario (P18).
 *
 * @param activo si el barrido arranca con la app; las pruebas de integración lo apagan
 * @param barrido cada cuánto se revisan las alertas abiertas
 */
@ConfigurationProperties("waypoint.alertas.reglas-propias")
public record BarridoReglasPropiasProperties(
        @DefaultValue("true") boolean activo, @DefaultValue("60s") Duration barrido) {}
