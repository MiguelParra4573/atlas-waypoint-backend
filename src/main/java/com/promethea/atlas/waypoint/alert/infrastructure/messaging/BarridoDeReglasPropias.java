package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import com.promethea.atlas.waypoint.alert.application.BarridoReglasPropiasProperties;
import com.promethea.atlas.waypoint.alert.application.CierreDeReglasPropias;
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
 * El disparador periódico del cierre de las alertas de zona y fuera de horario (P18): arranca con
 * la app y repite el barrido cada {@code waypoint.alertas.reglas-propias.barrido}. Se apaga con
 * {@code waypoint.alertas.reglas-propias.activo=false}. Cómo se repite, en {@link
 * RepeticionPeriodica}.
 */
@Component
@ConditionalOnProperty(
        name = "waypoint.alertas.reglas-propias.activo",
        havingValue = "true",
        matchIfMissing = true)
public class BarridoDeReglasPropias {

    private final CierreDeReglasPropias cierre;
    private final BarridoReglasPropiasProperties propiedades;
    private final Scheduler planificador;
    private @Nullable Disposable suscripcion;

    @Autowired
    public BarridoDeReglasPropias(
            CierreDeReglasPropias cierre, BarridoReglasPropiasProperties propiedades) {
        this(cierre, propiedades, Schedulers.parallel());
    }

    BarridoDeReglasPropias(
            CierreDeReglasPropias cierre,
            BarridoReglasPropiasProperties propiedades,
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
                RepeticionPeriodica.iniciar(
                        propiedades.barrido(), planificador, "reglas propias", cierre::barrer);
    }

    @PreDestroy
    public void detener() {
        if (suscripcion != null) {
            suscripcion.dispose();
            suscripcion = null;
        }
    }
}
