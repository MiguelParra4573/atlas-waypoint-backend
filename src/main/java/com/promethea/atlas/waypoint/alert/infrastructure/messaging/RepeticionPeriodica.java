package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import java.time.Duration;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;

/**
 * Lo que comparten los barridos: repetir una pasada cada cierto periodo. Una pasada que falla se
 * registra y la siguiente sigue; si una tarda más que el periodo, los disparos que se acumulan se
 * descartan.
 */
final class RepeticionPeriodica {

    private static final Logger LOG = LoggerFactory.getLogger(RepeticionPeriodica.class);

    private RepeticionPeriodica() {}

    static Disposable iniciar(
            Duration periodo, Scheduler planificador, String nombre, Supplier<Mono<Void>> pasada) {
        return Flux.interval(periodo, planificador)
                .onBackpressureDrop()
                .concatMap(
                        tic ->
                                pasada.get()
                                        .onErrorResume(
                                                error -> {
                                                    LOG.warn(
                                                            "Barrido de {} fallido", nombre, error);
                                                    return Mono.empty();
                                                }),
                        1)
                .subscribe();
    }
}
