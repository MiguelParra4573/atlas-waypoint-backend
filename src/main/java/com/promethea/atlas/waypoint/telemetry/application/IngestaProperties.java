package com.promethea.atlas.waypoint.telemetry.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.ingesta.*}: qué tanto insiste la ingesta de telemetría antes de
 * rendirse (G-WPT-020). Los valores por defecto son los que tenía el código antes de ser
 * propiedades; se ajustan con la prueba de carga.
 *
 * @param reintentos cuántas veces se reintenta un mensaje cuya escritura falló antes de mandarlo a
 *     {@code telemetry.dlt}
 * @param backoffInicial espera antes del primer reintento; cero reintenta de inmediato y deja sin
 *     efecto a {@code backoffMaximo}
 * @param backoffMaximo tope de la espera, que se duplica en cada reintento desde {@code
 *     backoffInicial}
 * @param timeoutEscritura cuánto puede tardar la escritura de un lote en Postgres antes de fallar;
 *     cero es sin tope
 */
@ConfigurationProperties("waypoint.ingesta")
public record IngestaProperties(
        int reintentos,
        Duration backoffInicial,
        Duration backoffMaximo,
        Duration timeoutEscritura) {}
