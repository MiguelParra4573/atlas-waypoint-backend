package com.promethea.atlas.waypoint.telemetry.application;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.detalle.*} del detalle de vehículo (P12).
 *
 * @param rangoPorDefecto el recorrido sin rango cubre este tiempo hacia atrás; la ficha fija 2 h
 * @param rangoMaximo tope del rango pedido. Nulo hasta decidir G-WPT-041: sin tope
 * @param limiteDePuntos tope de filas del recorrido. Nulo hasta decidir G-WPT-041: sin tope
 */
@ConfigurationProperties("waypoint.detalle")
public record DetalleProperties(
        Duration rangoPorDefecto,
        @Nullable Duration rangoMaximo,
        @Nullable Integer limiteDePuntos) {}
