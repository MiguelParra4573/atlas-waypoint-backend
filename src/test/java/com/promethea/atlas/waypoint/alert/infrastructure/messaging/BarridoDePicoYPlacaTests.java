package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.BarridoPicoYPlacaProperties;
import com.promethea.atlas.waypoint.alert.application.CierreDePicoYPlaca;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.scheduler.VirtualTimeScheduler;

class BarridoDePicoYPlacaTests {

    private final CierreDePicoYPlaca cierre = mock(CierreDePicoYPlaca.class);
    private final VirtualTimeScheduler reloj = VirtualTimeScheduler.create();
    private final BarridoDePicoYPlaca barrido =
            new BarridoDePicoYPlaca(
                    cierre, new BarridoPicoYPlacaProperties(true, Duration.ofSeconds(60)), reloj);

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
