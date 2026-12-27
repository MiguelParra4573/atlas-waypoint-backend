package com.promethea.atlas.waypoint.alert.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Las propiedades {@code waypoint.alertas.pico-y-placa.*} del barrido que cierra las alertas cuya
 * restricción ya no rige (P22).
 *
 * @param activo si el barrido arranca con la app; las pruebas de integración lo apagan
 * @param barrido cada cuánto se revisan las alertas abiertas
 */
@ConfigurationProperties("waypoint.alertas.pico-y-placa")
public record BarridoPicoYPlacaProperties(
        @DefaultValue("true") boolean activo, @DefaultValue("60s") Duration barrido) {}
