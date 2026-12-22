package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: avisar que una entrega cambió de estado. El adaptador escribe el evento en el
 * outbox, dentro de la transacción del cambio (T01, G-WPT-046).
 */
public interface DeliveryChangeNotifier {

    /** Vacío cuando el evento quedó registrado; el error tal cual si no. */
    Mono<Void> cambio(Delivery entrega);
}
