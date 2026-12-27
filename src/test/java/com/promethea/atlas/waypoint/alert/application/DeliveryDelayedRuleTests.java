package com.promethea.atlas.waypoint.alert.application;

import static com.promethea.atlas.waypoint.alert.domain.AlertType.DELIVERY_DELAYED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DeliveryDelayedRuleTests {

    private static final OffsetDateTime TS = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private final EntregasVigiladas entregas = mock(EntregasVigiladas.class);
    private final DeliveryDelayedRule regla = new DeliveryDelayedRule(entregas);
    private final UUID vehicleId = UUID.randomUUID();
    private final UUID deliveryId = UUID.randomUUID();
    private final PosicionEvaluada posicion =
            new PosicionEvaluada(vehicleId, TS, -12.05, -77.04, 40d);

    @Test
    void ventanaVencidaDaCandidataConLaEntrega() {
        when(entregas.activaDe(vehicleId))
                .thenReturn(Mono.just(new EntregaVigilada(deliveryId, TS.minusHours(1), false)));

        StepVerifier.create(regla.evaluar(posicion))
                .expectNextMatches(
                        c -> c.type() == DELIVERY_DELAYED && deliveryId.equals(c.deliveryId()))
                .verifyComplete();
    }

    @Test
    void entregaDentroDeVentanaNoDaCandidata() {
        when(entregas.activaDe(vehicleId))
                .thenReturn(Mono.just(new EntregaVigilada(deliveryId, TS.plusHours(1), false)));

        StepVerifier.create(regla.evaluar(posicion)).verifyComplete();
    }

    @Test
    void sinEntregaActivaNoDaCandidata() {
        when(entregas.activaDe(vehicleId)).thenReturn(Mono.empty());

        StepVerifier.create(regla.evaluar(posicion)).verifyComplete();
    }

    @Test
    void unaEntregaEntregadaNuncaEstaRetrasada() {
        when(entregas.activaDe(vehicleId))
                .thenReturn(Mono.just(new EntregaVigilada(deliveryId, TS.minusHours(1), true)));

        StepVerifier.create(regla.evaluar(posicion)).verifyComplete();
    }

    @Test
    void noCesaPorPosicionLaCierraLaEntrega() {
        StepVerifier.create(regla.cesa(posicion)).expectNext(false).verifyComplete();
    }

    @Test
    void elMotivoLlevaLosMinutosDeRetrasoSinLimite() {
        when(entregas.activaDe(vehicleId))
                .thenReturn(Mono.just(new EntregaVigilada(deliveryId, TS.minusMinutes(90), false)));

        StepVerifier.create(regla.evaluar(posicion))
                .assertNext(
                        c ->
                                assertThat(c.motivo())
                                        .isEqualTo(
                                                MotivoDeAlerta.en(posicion.punto())
                                                        .conMedida(90, null)))
                .verifyComplete();
    }
}
