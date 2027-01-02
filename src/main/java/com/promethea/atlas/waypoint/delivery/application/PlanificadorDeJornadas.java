package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta.Motivo;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Pone orden, trazo y horas previstas a las jornadas en borrador. No guarda nada: consulta al motor
 * de rutas, así que se llama fuera de una transacción.
 */
@Service
public class PlanificadorDeJornadas {

    /** Jornadas que se consultan al motor a la vez. */
    private static final int SIMULTANEAS = 4;

    private final RutaService rutas;

    public PlanificadorDeJornadas(RutaService rutas) {
        this.rutas = rutas;
    }

    /**
     * Ordena y traza las que no tienen trazo; las demás salen igual. Respeta el orden de la lista.
     * En cuanto el motor deja de responder, las que faltan quedan con su orden y sin trazo, sin
     * esperar por cada una.
     */
    public Flux<Workday> planificar(List<Workday> jornadas) {
        return Flux.defer(
                () -> {
                    var motorCaido = new AtomicBoolean();
                    return Flux.fromIterable(jornadas)
                            .flatMapSequential(
                                    jornada ->
                                            jornada.route() == null
                                                    ? ordenarYTrazar(jornada, motorCaido)
                                                    : Mono.just(jornada),
                                    SIMULTANEAS);
                });
    }

    /** Traza las paradas en el orden que tienen. Si no se puede, la jornada sale sin trazo. */
    public Mono<Workday> trazar(Workday jornada) {
        return trazar(jornada, new AtomicBoolean());
    }

    private Mono<Workday> ordenarYTrazar(Workday jornada, AtomicBoolean motorCaido) {
        if (motorCaido.get()) {
            return Mono.just(jornada);
        }
        return rutas.sugerirOrden(coordenada(jornada.origin()), coordenadas(jornada))
                .flatMap(
                        sugerido -> {
                            if (sugerido.fallo() != null) {
                                anotar(sugerido.fallo(), motorCaido);
                                return Mono.just(jornada);
                            }
                            List<WorkdayStop> enOrden =
                                    sugerido.orden().stream().map(jornada.stops()::get).toList();
                            return trazar(jornada.conParadas(enOrden), motorCaido);
                        });
    }

    private Mono<Workday> trazar(Workday jornada, AtomicBoolean motorCaido) {
        if (motorCaido.get()) {
            return Mono.just(jornada);
        }
        return rutas.trazar(coordenada(jornada.origin()), coordenadas(jornada))
                .doOnNext(trazado -> anotar(trazado.fallo(), motorCaido))
                .map(jornada::conTrazo);
    }

    /** Un punto sin calle es problema de su jornada; un motor que no responde, de todas. */
    private static void anotar(@Nullable FalloDeRuta fallo, AtomicBoolean motorCaido) {
        if (fallo != null && fallo.motivo() == Motivo.MOTOR_NO_DISPONIBLE) {
            motorCaido.set(true);
        }
    }

    private static List<Coordenada> coordenadas(Workday jornada) {
        return jornada.stops().stream().map(parada -> coordenada(parada.location())).toList();
    }

    private static Coordenada coordenada(Location punto) {
        return new Coordenada(punto.lat().doubleValue(), punto.lon().doubleValue());
    }
}
