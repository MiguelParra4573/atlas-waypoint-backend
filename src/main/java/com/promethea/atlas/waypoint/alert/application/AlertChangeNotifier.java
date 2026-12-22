package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: avisar que una alerta cambió de estado, a {@code alerts.events} y al sink del
 * stream SSE. Sin adaptador ni uso en {@link AlertService} hasta decidir G-WPT-022, G-WPT-023 y
 * G-WPT-046.
 */
public interface AlertChangeNotifier {

    /** Vacío cuando el aviso salió. */
    Mono<Void> cambio(Alert alerta);
}
