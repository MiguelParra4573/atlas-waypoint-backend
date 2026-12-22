package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code NO_SIGNAL}: la alerta no nace de una posición sino de la falta de ellas, así que la
 * crea el barrido {@link DeteccionDeSinSenal} (G-WPT-036). Lo único que esta regla hace con una
 * posición es cerrarla: si llegó una, el vehículo volvió a dar señal.
 */
@Component
public class NoSignalRule implements AlertRule {

    @Override
    public AlertType tipo() {
        return AlertType.NO_SIGNAL;
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        return Mono.empty();
    }

    @Override
    public Mono<Boolean> cesa(PosicionEvaluada posicion) {
        return Mono.just(true);
    }
}
