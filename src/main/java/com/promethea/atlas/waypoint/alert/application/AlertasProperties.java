package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.Duration;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code waypoint.alertas.*}. Los umbrales que la ficha no fija quedan sin valor:
 * una regla con su umbral nulo no se evalúa, en vez de evaluarse con un número inventado.
 *
 * @param lecturasDeExceso N de {@code SPEEDING}: lecturas seguidas sobre el límite (G-WPT-034)
 * @param paradaMinima X de {@code LONG_STOP}: cuánto tiempo casi detenido (G-WPT-034)
 * @param limiteGlobalKmh el límite cuando la geocerca no tiene uno (G-WPT-006: el modelo está
 *     decidido, el valor no)
 * @param severidades qué severidad lleva cada tipo (G-WPT-035). Sin entrada, la alerta no se crea
 * @param topic el topic de {@code alerts.events}
 */
@ConfigurationProperties("waypoint.alertas")
public record AlertasProperties(
        @Nullable Integer lecturasDeExceso,
        @Nullable Duration paradaMinima,
        @Nullable Integer limiteGlobalKmh,
        Map<AlertType, AlertSeverity> severidades,
        String topic) {

    public AlertasProperties {
        severidades = severidades == null ? Map.of() : Map.copyOf(severidades);
    }
}
