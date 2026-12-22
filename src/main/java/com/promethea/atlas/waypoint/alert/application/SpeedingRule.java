package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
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
    private final ReglasDeAlerta reglas;

    public SpeedingRule(ZonasDelVehiculo zonas, EstadoDeVentanas ventanas, ReglasDeAlerta reglas) {
        this.zonas = zonas;
        this.ventanas = ventanas;
        this.reglas = reglas;
    }

    @Override
    public AlertType tipo() {
        return AlertType.SPEEDING;
    }

    /** Cesa con una lectura en o bajo el límite; sin velocidad o sin límite no se decide. */
    @Override
    public Mono<Boolean> cesa(PosicionEvaluada posicion) {
        Double velocidad = posicion.speedKmh();
        if (velocidad == null) {
            return Mono.just(false);
        }
        return reglas.de(AlertType.SPEEDING)
                .flatMap(
                        regla ->
                                zonas.situacion(posicion.vehicleId(), posicion.punto())
                                        .map(
                                                situacion -> {
                                                    Integer limite = situacion.limiteKmh();
                                                    if (limite == null) {
                                                        limite = regla.limiteGlobalKmh();
                                                    }
                                                    return limite != null && velocidad <= limite;
                                                }));
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        Double velocidad = posicion.speedKmh();
        if (velocidad == null) {
            return Mono.empty();
        }
        return reglas.de(AlertType.SPEEDING).flatMap(regla -> evaluar(posicion, velocidad, regla));
    }

    private Mono<Candidata> evaluar(
            PosicionEvaluada posicion, double velocidad, ReglaDeAlerta regla) {
        Integer lecturasDeExceso = regla.lecturasDeExceso();
        // G-WPT-034: sin N configurado la regla no se evalúa.
        if (lecturasDeExceso == null) {
            return Mono.empty();
        }
        return zonas.situacion(posicion.vehicleId(), posicion.punto())
                .flatMap(
                        situacion -> {
                            Integer limite = situacion.limiteKmh();
                            if (limite == null) {
                                // G-WPT-006: sin límite global configurado no hay con qué comparar.
                                limite = regla.limiteGlobalKmh();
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
