package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import com.promethea.atlas.waypoint.alert.application.DeteccionDeSinSenal;
import com.promethea.atlas.waypoint.alert.application.SinSenalProperties;
import jakarta.annotation.PreDestroy;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * El disparador periódico de {@code NO_SIGNAL} (G-WPT-036): arranca con la app y repite el barrido
 * cada {@code waypoint.alertas.sin-senal.barrido}. Se apaga con {@code
 * waypoint.alertas.sin-senal.activo=false}. Cómo se repite, en {@link RepeticionPeriodica}.
 */
@Component
@ConditionalOnProperty(
        name = "waypoint.alertas.sin-senal.activo",
        havingValue = "true",
        matchIfMissing = true)
public class BarridoDeSinSenal {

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
                RepeticionPeriodica.iniciar(
                        propiedades.barrido(), planificador, "NO_SIGNAL", deteccion::barrer);
    }

    @PreDestroy
    public void detener() {
        if (suscripcion != null) {
            suscripcion.dispose();
            suscripcion = null;
        }
    }
}
