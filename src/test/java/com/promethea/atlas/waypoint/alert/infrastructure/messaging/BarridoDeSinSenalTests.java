package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.DeteccionDeSinSenal;
import com.promethea.atlas.waypoint.alert.application.SinSenalProperties;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.scheduler.VirtualTimeScheduler;

class BarridoDeSinSenalTests {

    private final DeteccionDeSinSenal deteccion = mock(DeteccionDeSinSenal.class);
    private final VirtualTimeScheduler reloj = VirtualTimeScheduler.create();
    private final BarridoDeSinSenal barrido =
            new BarridoDeSinSenal(
                    deteccion,
                    new SinSenalProperties(true, Duration.ofSeconds(30), Duration.ofSeconds(60)),
                    reloj);

    @Test
    void barreCadaPeriodoYSeDetieneAlApagar() {
        when(deteccion.barrer()).thenReturn(Mono.empty());

        barrido.iniciar();
        verify(deteccion, times(0)).barrer();
        reloj.advanceTimeBy(Duration.ofSeconds(30));
        verify(deteccion, times(1)).barrer();
        reloj.advanceTimeBy(Duration.ofSeconds(60));
        verify(deteccion, times(3)).barrer();

        barrido.detener();
        reloj.advanceTimeBy(Duration.ofSeconds(120));
        verify(deteccion, times(3)).barrer();
    }

    @Test
    void unBarridoQueFallaNoDetieneLosSiguientes() {
        AtomicInteger llamadas = new AtomicInteger();
        when(deteccion.barrer())
                .thenAnswer(
                        inv ->
                                llamadas.incrementAndGet() == 1
                                        ? Mono.error(new IllegalStateException("db"))
                                        : Mono.empty());

        barrido.iniciar();
        reloj.advanceTimeBy(Duration.ofSeconds(90));

        verify(deteccion, times(3)).barrer();
        barrido.detener();
    }
}
