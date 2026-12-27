package com.promethea.atlas.waypoint.alert.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.CondicionDeRegla.Veredicto;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** Lo que la condición hace cuando Redis falla; el resto va contra Redis real. */
class OffHoursRuleTests {

    private static final Instant AHORA = Instant.parse("2026-12-14T12:00:00Z");

    private final EstadoDeMovimiento estado = mock(EstadoDeMovimiento.class);
    private final OffHoursRule condicion =
            new OffHoursRule(estado, Clock.fixed(AHORA, ZoneOffset.UTC));

    private final ReglaDeAlerta regla =
            new ReglaDeAlerta(
                    AlertType.OFF_HOURS,
                    true,
                    AlertSeverity.LOW,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    UUID.randomUUID(),
                    "Noches",
                    List.of("VAN"));

    private static PosicionEvaluada aVelocidad(double velocidad) {
        return new PosicionEvaluada(
                UUID.randomUUID(),
                OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC),
                -0.18,
                -78.50,
                velocidad);
    }

    @Test
    void siRedisNoAnotaElMovimientoLaAlertaSeAbreIgual() {
        when(estado.movimiento(any(), any(), any()))
                .thenReturn(Mono.error(new IllegalStateException("redis")));

        StepVerifier.create(condicion.evaluar(regla, aVelocidad(30)))
                .expectNext(Veredicto.ABRE)
                .verifyComplete();
    }

    @Test
    void siRedisNoDiceDesdeCuandoEstaQuietoNoCierra() {
        when(estado.quietoDesde(any(), any(), any()))
                .thenReturn(Mono.error(new IllegalStateException("redis")));

        StepVerifier.create(condicion.evaluar(regla, aVelocidad(0)))
                .expectError(IllegalStateException.class)
                .verify();
    }
}
