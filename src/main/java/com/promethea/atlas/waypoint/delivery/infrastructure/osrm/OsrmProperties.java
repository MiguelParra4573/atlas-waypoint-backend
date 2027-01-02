package com.promethea.atlas.waypoint.delivery.infrastructure.osrm;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades del motor de rutas.
 *
 * @param url dirección de OSRM, sin barra final
 * @param espera cuánto se espera cada intento; hay un solo reintento
 * @param distanciaMaximaACalleM a más de estos metros de la calle más cercana, un punto se da por
 *     sin calle. Sin este tope OSRM acepta cualquier punto y lo arrastra hasta el borde de su mapa
 */
@ConfigurationProperties("waypoint.rutas")
public record OsrmProperties(String url, Duration espera, int distanciaMaximaACalleM) {}
