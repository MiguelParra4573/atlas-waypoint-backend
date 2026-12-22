package com.promethea.atlas.waypoint.kpi.application;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.kpis.*} (G-WPT-042, G-WPT-043).
 *
 * @param zona zona del día operativo, para el rango por defecto
 * @param rangoMaximo largo máximo de un rango pedido
 * @param velocidadMaximaKmh velocidad implícita sobre la cual un tramo de GPS se descarta
 */
@ConfigurationProperties("waypoint.kpis")
public record KpisProperties(ZoneId zona, Duration rangoMaximo, double velocidadMaximaKmh) {}
