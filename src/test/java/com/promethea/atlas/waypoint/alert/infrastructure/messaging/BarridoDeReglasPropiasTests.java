package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.BarridoReglasPropiasProperties;
import com.promethea.atlas.waypoint.alert.application.CierreDeReglasPropias;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.scheduler.VirtualTimeScheduler;

class BarridoDeReglasPropiasTests {

    private final CierreDeReglasPropias cierre = mock(CierreDeReglasPropias.class);
    private final VirtualTimeScheduler reloj = VirtualTimeScheduler.create();
    private final BarridoDeReglasPropias barrido =
            new BarridoDeReglasPropias(
                    cierre,
                    new BarridoReglasPropiasProperties(true, Duration.ofSeconds(60)),
                    reloj);

    @Test
    void barreCadaMinutoAunqueUnaPasadaFalleYSeDetiene() {
        when(cierre.barrer())
                .thenReturn(Mono.error(new IllegalStateException("base")))
                .thenReturn(Mono.empty());

        barrido.iniciar();
        reloj.advanceTimeBy(Duration.ofSeconds(59));
        verify(cierre, never()).barrer();
        reloj.advanceTimeBy(Duration.ofSeconds(61));
        verify(cierre, times(2)).barrer();

        barrido.detener();
        reloj.advanceTimeBy(Duration.ofMinutes(5));
        verify(cierre, times(2)).barrer();
    }
}
