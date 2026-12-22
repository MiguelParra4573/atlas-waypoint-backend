package com.promethea.atlas.waypoint.delivery.infrastructure.alert;

import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.delivery.application.AlertasDeEntrega;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.util.Objects;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link AlertasDeEntrega} hacia el módulo alert, por su {@code application}. La
 * alerta {@code DELIVERY_DELAYED} la abre la regla de P14 al llegar posiciones, no este aviso, así
 * que {@code retrasada} no hace nada; {@code entregada} cierra las alertas abiertas de la entrega.
 */
@Component
public class AlertasDeEntregaAdapter implements AlertasDeEntrega {

    private final AlertService alertas;

    public AlertasDeEntregaAdapter(AlertService alertas) {
        this.alertas = alertas;
    }

    @Override
    public Mono<Void> retrasada(Delivery entrega) {
        return Mono.empty();
    }

    @Override
    public Mono<Void> entregada(Delivery entrega) {
        return alertas.resolverPorEntrega(Objects.requireNonNull(entrega.id()));
    }
}
