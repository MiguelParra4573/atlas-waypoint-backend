package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: avisar que una alerta se creó, se reconoció o se resolvió. El adaptador escribe
 * el evento en el outbox, y como {@code AlertService} lo llama dentro de su transacción, el cambio
 * y el evento persisten juntos o ninguno (T01, G-WPT-046). El tipo de evento sale del {@code
 * status} que lleva la alerta.
 */
public interface AlertChangeNotifier {

    /** Vacío cuando el evento quedó registrado; el error tal cual si no. */
    Mono<Void> cambio(Alert alerta);
}
