package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import com.promethea.atlas.waypoint.alert.application.BarridoPicoYPlacaProperties;
import com.promethea.atlas.waypoint.alert.application.CierreDePicoYPlaca;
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
 * El disparador periódico del cierre de {@code PICO_Y_PLACA} (P22): arranca con la app y repite el
 * barrido cada {@code waypoint.alertas.pico-y-placa.barrido}. Se apaga con {@code
 * waypoint.alertas.pico-y-placa.activo=false}. Un barrido que falla se registra y el siguiente
 * sigue; si uno tarda más que el periodo, los disparos que se acumulan se descartan.
 */
@Component
@ConditionalOnProperty(
        name = "waypoint.alertas.pico-y-placa.activo",
        havingValue = "true",
        matchIfMissing = true)
public class BarridoDePicoYPlaca {

    private static final Logger LOG = LoggerFactory.getLogger(BarridoDePicoYPlaca.class);

    private final CierreDePicoYPlaca cierre;
    private final BarridoPicoYPlacaProperties propiedades;
    private final Scheduler planificador;
    private @Nullable Disposable suscripcion;

    @Autowired
    public BarridoDePicoYPlaca(CierreDePicoYPlaca cierre, BarridoPicoYPlacaProperties propiedades) {
        this(cierre, propiedades, Schedulers.parallel());
    }

    BarridoDePicoYPlaca(
            CierreDePicoYPlaca cierre,
            BarridoPicoYPlacaProperties propiedades,
            Scheduler planificador) {
        this.cierre = cierre;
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
                                        cierre.barrer()
                                                .onErrorResume(
                                                        error -> {
                                                            LOG.warn(
                                                                    "Barrido de PICO_Y_PLACA"
                                                                            + " fallido",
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
