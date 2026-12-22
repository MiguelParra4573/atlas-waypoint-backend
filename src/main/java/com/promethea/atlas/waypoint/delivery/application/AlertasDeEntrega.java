package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: avisa que una entrega pasó a {@code DELAYED} para que se abra la alerta {@code
 * DELIVERY_DELAYED}. No crea ni deduplica la alerta: eso es de P14.
 */
public interface AlertasDeEntrega {

    /** Vacío cuando la alerta quedó abierta, o actualizada si ya había una. */
    Mono<Void> retrasada(Delivery entrega);
}
