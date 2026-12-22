package com.promethea.atlas.waypoint.telemetry.application;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.detalle.*} del detalle de vehículo (P12).
 *
 * @param rangoPorDefecto el recorrido sin rango cubre este tiempo hacia atrás; la ficha fija 2 h
 * @param rangoMaximo tope del rango pedido (G-WPT-041); excederlo da 422. Nulo: sin tope
 * @param limiteDePuntos tope de puntos de la respuesta; si hay más se reducen con Douglas-Peucker.
 *     Nulo: sin tope
 * @param toleranciaMetros tolerancia inicial de Douglas-Peucker; se duplica hasta cumplir el tope
 */
@ConfigurationProperties("waypoint.detalle")
public record DetalleProperties(
        Duration rangoPorDefecto,
        @Nullable Duration rangoMaximo,
        @Nullable Integer limiteDePuntos,
        double toleranciaMetros) {}
