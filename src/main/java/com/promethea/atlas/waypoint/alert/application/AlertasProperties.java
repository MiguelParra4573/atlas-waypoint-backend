package com.promethea.atlas.waypoint.alert.application;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Las propiedades {@code waypoint.alertas.*} que siguen en configuración: el topic y la vida de las
 * ventanas. Los umbrales, severidades y la activación de cada regla viven desde P18 en {@code
 * alert_rule_config} ({@link ReglasDeAlerta}); los valores que {@code application.properties}
 * conserva bajo este prefijo son la semilla documentada de la migración 012 y nada los lee.
 *
 * @param topic el topic de {@code alerts.events}
 * @param ttlVentanas cuánto sobrevive en Redis la ventana de {@code SPEEDING} o {@code LONG_STOP}
 *     de un vehículo que dejó de emitir. Cada lectura la renueva, así que solo tiene que superar el
 *     intervalo entre lecturas, no el umbral de la regla
 */
@ConfigurationProperties("waypoint.alertas")
public record AlertasProperties(String topic, @DefaultValue("1h") Duration ttlVentanas) {

    public AlertasProperties {
        // PEXPIRE con cero o menos borra la clave: la ventana no llegaría a acumular.
        if (ttlVentanas.toMillis() <= 0) {
            throw new IllegalArgumentException(
                    "waypoint.alertas.ttl-ventanas debe ser de al menos 1ms: " + ttlVentanas);
        }
    }
}
