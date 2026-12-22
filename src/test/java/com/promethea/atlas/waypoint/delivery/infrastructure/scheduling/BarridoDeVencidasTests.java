package com.promethea.atlas.waypoint.delivery.infrastructure.scheduling;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.delivery.application.CicloDeEntregaService;
import com.promethea.atlas.waypoint.delivery.application.EntregasProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

class BarridoDeVencidasTests {

    private final CicloDeEntregaService ciclo = mock(CicloDeEntregaService.class);
    private final BarridoDeVencidas barrido =
            new BarridoDeVencidas(ciclo, new EntregasProperties(Duration.ofSeconds(60), true));

    @Test
    void cadaPeriodoLlamaAMarcarVencidas() {
        when(ciclo.marcarVencidas()).thenReturn(Flux.empty());

        StepVerifier.withVirtualTime(barrido::flujo)
                .thenAwait(Duration.ofSeconds(180))
                .expectNextCount(3)
                .thenCancel()
                .verify();

        verify(ciclo, times(3)).marcarVencidas();
    }

    @Test
    void unaPasadaQueFallaNoDetieneElBarrido() {
        when(ciclo.marcarVencidas())
                .thenReturn(Flux.error(new IllegalStateException("db")))
                .thenReturn(Flux.empty());

        StepVerifier.withVirtualTime(barrido::flujo)
                .thenAwait(Duration.ofSeconds(120))
                .expectNextCount(2)
                .thenCancel()
                .verify();
    }
}
