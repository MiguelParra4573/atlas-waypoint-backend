package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code SPEEDING}: sobre el límite en N lecturas seguidas. El límite es el de la geocerca
 * donde está el vehículo o, si no tiene, el global. El conteo vive en Redis.
 *
 * <p>Reevaluar la misma lectura suma dos veces: la regla no es idempotente (G-WPT-019).
 */
@Component
public class SpeedingRule implements AlertRule {

    private final ZonasDelVehiculo zonas;
    private final EstadoDeVentanas ventanas;
    private final AlertasProperties propiedades;

    public SpeedingRule(
            ZonasDelVehiculo zonas, EstadoDeVentanas ventanas, AlertasProperties propiedades) {
        this.zonas = zonas;
        this.ventanas = ventanas;
        this.propiedades = propiedades;
    }

    @Override
    public AlertType tipo() {
        return AlertType.SPEEDING;
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        Double velocidad = posicion.speedKmh();
        Integer lecturasDeExceso = propiedades.lecturasDeExceso();
        // Sin decidir G-WPT-034: sin N configurado la regla no se evalúa.
        if (velocidad == null || lecturasDeExceso == null) {
            return Mono.empty();
        }
        return zonas.situacion(posicion.vehicleId(), posicion.punto())
                .flatMap(
                        situacion -> {
                            Integer limite = situacion.limiteKmh();
                            if (limite == null) {
                                // Sin decidir G-WPT-006: el límite global no tiene valor.
                                limite = propiedades.limiteGlobalKmh();
                            }
                            if (limite == null) {
                                return Mono.empty();
                            }
                            if (velocidad <= limite) {
                                return ventanas.reiniciar(posicion.vehicleId(), AlertType.SPEEDING)
                                        .then(Mono.<Candidata>empty());
                            }
                            return ventanas.sumarExceso(posicion.vehicleId())
                                    .filter(seguidas -> seguidas >= lecturasDeExceso)
                                    .map(seguidas -> Candidata.de(posicion.vehicleId(), tipo()));
                        });
    }
}
