package com.promethea.atlas.waypoint.alert.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.UltimasSenales.UltimaSenal;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DeteccionDeSinSenalTests {

    private static final Instant AHORA = Instant.parse("2026-12-15T10:00:00Z");

    private final UltimasSenales senales = mock(UltimasSenales.class);
    private final DeteccionDeAlertas deteccion = mock(DeteccionDeAlertas.class);
    private final DeteccionDeSinSenal barrido =
            new DeteccionDeSinSenal(
                    senales,
                    deteccion,
                    new SinSenalProperties(true, Duration.ofSeconds(30), Duration.ofSeconds(60)),
                    Clock.fixed(AHORA, ZoneOffset.UTC));

    private final UUID callado = UUID.randomUUID();
    private final UUID conSenal = UUID.randomUUID();
    private final UUID justoEnElUmbral = UUID.randomUUID();

    private static OffsetDateTime haceSegundos(long segundos) {
        return OffsetDateTime.ofInstant(AHORA.minusSeconds(segundos), ZoneOffset.UTC);
    }

    @Test
    void registraNoSignalSoloDeLosQueSuperanElUmbral() {
        when(senales.deVehiculosOperativos())
                .thenReturn(
                        Flux.just(
                                new UltimaSenal(callado, haceSegundos(61)),
                                new UltimaSenal(conSenal, haceSegundos(5)),
                                new UltimaSenal(justoEnElUmbral, haceSegundos(60))));
        when(deteccion.registrar(any())).thenReturn(Mono.empty());

        StepVerifier.create(barrido.barrer()).verifyComplete();

        verify(deteccion).registrar(Candidata.de(callado, AlertType.NO_SIGNAL));
        verify(deteccion, never()).registrar(Candidata.de(conSenal, AlertType.NO_SIGNAL));
        verify(deteccion, never()).registrar(Candidata.de(justoEnElUmbral, AlertType.NO_SIGNAL));
    }

    @Test
    void sinVehiculosNoHaceNada() {
        when(senales.deVehiculosOperativos()).thenReturn(Flux.empty());

        StepVerifier.create(barrido.barrer()).verifyComplete();

        verify(deteccion, never()).registrar(any());
    }
}
