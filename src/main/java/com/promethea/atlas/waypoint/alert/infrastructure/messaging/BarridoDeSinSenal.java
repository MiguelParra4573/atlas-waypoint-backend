package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import com.promethea.atlas.waypoint.alert.application.DeteccionDeSinSenal;
import com.promethea.atlas.waypoint.alert.application.SinSenalProperties;
import jakarta.annotation.PreDestroy;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * El disparador periódico de {@code NO_SIGNAL} (G-WPT-036): arranca con la app y repite el barrido
 * cada {@code waypoint.alertas.sin-senal.barrido}. Se apaga con {@code
 * waypoint.alertas.sin-senal.activo=false}. Un barrido que falla se registra y el siguiente sigue;
 * si uno tarda más que el periodo, los disparos que se acumulan se descartan.
 */
@Component
@ConditionalOnProperty(
        name = "waypoint.alertas.sin-senal.activo",
        havingValue = "true",
        matchIfMissing = true)
public class BarridoDeSinSenal {

    private static final Logger LOG = LoggerFactory.getLogger(BarridoDeSinSenal.class);

    private final DeteccionDeSinSenal deteccion;
    private final SinSenalProperties propiedades;
    private final Scheduler planificador;
    private @Nullable Disposable suscripcion;

    @Autowired
    public BarridoDeSinSenal(DeteccionDeSinSenal deteccion, SinSenalProperties propiedades) {
        this(deteccion, propiedades, Schedulers.parallel());
    }

    BarridoDeSinSenal(
            DeteccionDeSinSenal deteccion, SinSenalProperties propiedades, Scheduler planificador) {
        this.deteccion = deteccion;
        this.propiedades = propiedades;
        this.planificador = planificador;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        if (suscripcion != null) {
            return;
        }
        suscripcion =
                Flux.interval(propiedades.barrido(), planificador)
                        .onBackpressureDrop()
                        .concatMap(
                                tic ->
                                        deteccion
                                                .barrer()
                                                .onErrorResume(
                                                        error -> {
                                                            LOG.warn(
                                                                    "Barrido de NO_SIGNAL fallido",
                                                                    error);
                                                            return Mono.empty();
                                                        }),
                                1)
                        .subscribe();
    }

    @PreDestroy
    public void detener() {
        if (suscripcion != null) {
            suscripcion.dispose();
            suscripcion = null;
        }
    }
}
