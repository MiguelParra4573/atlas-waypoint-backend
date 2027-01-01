package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code SPEEDING}: sobre el límite en N lecturas seguidas. El límite lo calcula {@link
 * LimiteVigente}, el mismo que ve la pantalla. El conteo vive en Redis.
 *
 * <p>Reevaluar la misma lectura suma dos veces: la regla no es idempotente (G-WPT-019).
 */
@Component
public class SpeedingRule implements AlertRule {

    private final LimiteVigente limites;
    private final EstadoDeVentanas ventanas;
    private final ReglasDeAlerta reglas;

    public SpeedingRule(LimiteVigente limites, EstadoDeVentanas ventanas, ReglasDeAlerta reglas) {
        this.limites = limites;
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
        return limites.en(posicion.vehicleId(), posicion.lat(), posicion.lon())
                .map(
                        rige -> {
                            Integer limite = rige.limiteKmh();
                            return limite != null && velocidad <= limite;
                        });
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        Double velocidad = posicion.speedKmh();
        if (velocidad == null) {
            return Mono.empty();
        }
        return reglas.vigente(AlertType.SPEEDING, posicion.vehicleId())
                .flatMap(regla -> evaluar(posicion, velocidad, regla));
    }

    private Mono<Candidata> evaluar(
            PosicionEvaluada posicion, double velocidad, ReglaDeAlerta regla) {
        Integer lecturasDeExceso = regla.lecturasDeExceso();
        // G-WPT-034: sin N configurado la regla no se evalúa.
        if (lecturasDeExceso == null) {
            return Mono.empty();
        }
        return limites.segun(regla, posicion.vehicleId(), posicion.punto())
                .flatMap(
                        rige -> {
                            Integer limite = rige.limiteKmh();
                            // G-WPT-006: sin límite global configurado no hay con qué comparar.
                            if (limite == null) {
                                return Mono.empty();
                            }
                            if (velocidad <= limite) {
                                return ventanas.reiniciar(posicion.vehicleId(), AlertType.SPEEDING)
                                        .then(Mono.<Candidata>empty());
                            }
                            return ventanas.sumarExceso(posicion.vehicleId())
                                    .filter(seguidas -> seguidas >= lecturasDeExceso)
                                    .map(
                                            seguidas ->
                                                    Candidata.de(posicion.vehicleId(), tipo())
                                                            .conMotivo(
                                                                    motivo(
                                                                            posicion,
                                                                            velocidad,
                                                                            limite,
                                                                            rige.zona())));
                        });
    }

    private static MotivoDeAlerta motivo(
            PosicionEvaluada posicion, double velocidad, int limite, @Nullable String zona) {
        return MotivoDeAlerta.en(posicion.punto())
                .conMedida(velocidad, (double) limite)
                .conZona(zona);
    }
}
