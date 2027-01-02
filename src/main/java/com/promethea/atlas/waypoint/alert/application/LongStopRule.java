package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import java.time.Duration;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code LONG_STOP}: casi detenido más de X tiempo y fuera del radio de todo punto de
 * entrega. La marca de inicio de la parada vive en Redis.
 */
@Component
public class LongStopRule implements AlertRule {

    private final EntregasVigiladas entregas;
    private final EstadoDeVentanas ventanas;
    private final ReglasDeAlerta reglas;

    public LongStopRule(
            EntregasVigiladas entregas, EstadoDeVentanas ventanas, ReglasDeAlerta reglas) {
        this.entregas = entregas;
        this.ventanas = ventanas;
        this.reglas = reglas;
    }

    @Override
    public AlertType tipo() {
        return AlertType.LONG_STOP;
    }

    /** Cesa al moverse: una lectura con velocidad de 1 km/h o más. Sin velocidad no se decide. */
    @Override
    public Mono<Boolean> cesa(PosicionEvaluada posicion) {
        return Mono.just(posicion.speedKmh() != null && !posicion.detenido());
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        return reglas.vigente(AlertType.LONG_STOP, posicion.vehicleId())
                .flatMap(
                        regla -> {
                            Integer segundos = regla.paradaMinimaS();
                            // G-WPT-034: sin X configurado la regla no se evalúa.
                            return segundos == null
                                    ? Mono.<Candidata>empty()
                                    : evaluar(posicion, Duration.ofSeconds(segundos));
                        });
    }

    private Mono<Candidata> evaluar(PosicionEvaluada posicion, Duration paradaMinima) {
        if (!posicion.detenido()) {
            return ventanas.reiniciar(posicion.vehicleId(), AlertType.LONG_STOP)
                    .then(Mono.<Candidata>empty());
        }
        return entregas.puntosCercanos(posicion)
                .any(punto -> punto.cubre(posicion.punto()))
                .filter(enUnPunto -> !enUnPunto)
                .flatMap(sinPunto -> ventanas.inicioDeParada(posicion.vehicleId(), posicion.ts()))
                .filter(
                        inicio ->
                                Duration.between(inicio, posicion.ts()).compareTo(paradaMinima)
                                        >= 0)
                .map(
                        inicio ->
                                Candidata.de(posicion.vehicleId(), tipo())
                                        .conMotivo(
                                                MotivoDeAlerta.en(posicion.punto())
                                                        .conMedida(
                                                                MotivoDeAlerta.minutos(
                                                                        Duration.between(
                                                                                inicio,
                                                                                posicion.ts())),
                                                                MotivoDeAlerta.minutos(
                                                                        paradaMinima))));
    }
}
