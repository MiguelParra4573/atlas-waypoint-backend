package com.promethea.atlas.waypoint.telemetry.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Las propiedades {@code waypoint.ingesta.*} de la ingesta por HTTP (Fase 10), junto a las de
 * reintentos de {@link IngestaProperties}.
 *
 * @param traccarSecreto valor que {@code POST /ingesta/traccar} exige en {@code
 *     X-Waypoint-Secreto}; vacío apaga el endpoint (503)
 * @param precisionMaximaM una lectura con peor precisión (más metros) se descarta con 422
 * @param limitePorDispositivo lecturas por IMEI y ventana de {@code waypoint.rate-limit.ventana}
 * @param futuroMaximo cuánto puede adelantarse la hora de una lectura al reloj del servidor
 */
@ConfigurationProperties("waypoint.ingesta")
public record IngestaHttpProperties(
        @DefaultValue("") String traccarSecreto,
        @DefaultValue("200") int precisionMaximaM,
        @DefaultValue("120") int limitePorDispositivo,
        @DefaultValue("5m") Duration futuroMaximo) {}
