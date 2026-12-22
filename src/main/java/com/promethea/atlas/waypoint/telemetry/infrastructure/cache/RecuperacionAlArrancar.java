package com.promethea.atlas.waypoint.telemetry.infrastructure.cache;

import com.promethea.atlas.waypoint.telemetry.application.ReconstruccionDeUltimas;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Dispara la reconstrucción de Redis al arrancar (G-WPT-009). No bloquea el arranque: la API ya
 * atiende, y un snapshot que llegue antes se suma a la misma reconstrucción. {@code
 * waypoint.telemetry.recuperar-al-arrancar=false} la apaga, para las pruebas.
 */
@Component
@ConditionalOnProperty(
        name = "waypoint.telemetry.recuperar-al-arrancar",
        havingValue = "true",
        matchIfMissing = true)
public class RecuperacionAlArrancar {

    private final ReconstruccionDeUltimas reconstruccion;

    public RecuperacionAlArrancar(ReconstruccionDeUltimas reconstruccion) {
        this.reconstruccion = reconstruccion;
    }

    @EventListener(ApplicationReadyEvent.class)
    void alEstarListo() {
        reconstruccion.alArrancar().subscribe();
    }
}
