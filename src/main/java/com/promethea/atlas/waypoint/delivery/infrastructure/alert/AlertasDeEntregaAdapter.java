package com.promethea.atlas.waypoint.delivery.infrastructure.alert;

import com.promethea.atlas.waypoint.delivery.application.AlertasDeEntrega;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link AlertasDeEntrega}. El caso de uso de alertas es de P14 y todavía no existe:
 * hasta entonces el aviso no hace nada, para que el resto de P13 funcione. Quedan abiertas
 * G-WPT-022 (alerts.events no tiene consumidor) y G-WPT-046 (si publicar falla tras guardar
 * DELAYED).
 */
@Component
public class AlertasDeEntregaAdapter implements AlertasDeEntrega {

    @Override
    public Mono<Void> retrasada(Delivery entrega) {
        // TODO(P14): llamar al caso de uso de alert/application con DELIVERY_DELAYED.
        return Mono.empty();
    }
}
