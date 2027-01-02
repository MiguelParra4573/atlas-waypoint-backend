package com.promethea.atlas.waypoint.alert.application;

import static com.promethea.atlas.waypoint.alert.domain.AlertType.LONG_STOP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoDeEntrega;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class LongStopRuleTests {

    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private final EntregasVigiladas entregas = mock(EntregasVigiladas.class);
    private final EstadoDeVentanas ventanas = mock(EstadoDeVentanas.class);
    private final LongStopRule regla =
            new LongStopRule(entregas, ventanas, ReglasDePrueba.con(ReglasDePrueba.longStop(600)));
    private final UUID vehicleId = UUID.randomUUID();

    /** Un punto de 100 m de radio en el origen del mapa de la prueba. */
    private final PuntoDeEntrega punto = new PuntoDeEntrega(new PuntoGeo(-12.0, -77.0), 100);

    @BeforeEach
    void preparar() {
        when(entregas.puntosCercanos(any())).thenReturn(Flux.just(punto));
        when(ventanas.reiniciar(any(), any())).thenReturn(Mono.empty());
    }

    private PosicionEvaluada detenidoA(double grados, double velocidad) {
        return new PosicionEvaluada(vehicleId, AHORA, -12.0 + grados, -77.0, velocidad);
    }

    /** Unos 200 metros al norte del punto. */
    private static final double LEJOS = 0.0018;

    /** Unos 50 metros al norte del punto. */
    private static final double CERCA = 0.00045;

    @Test
    void paradaLargaFueraDeUnPuntoDaCandidata() {
        when(ventanas.inicioDeParada(vehicleId, AHORA))
                .thenReturn(Mono.just(AHORA.minusMinutes(11)));

        StepVerifier.create(regla.evaluar(detenidoA(LEJOS, 0d)))
                .expectNextMatches(c -> c.type() == LONG_STOP && c.vehicleId().equals(vehicleId))
                .verifyComplete();
    }

    @Test
    void paradaDentroDelRadioNoDaCandidata() {
        StepVerifier.create(regla.evaluar(detenidoA(CERCA, 0d))).verifyComplete();

        verify(ventanas, never()).inicioDeParada(any(), any());
    }

    @Test
    void paradaCortaNoDaCandidata() {
        when(ventanas.inicioDeParada(vehicleId, AHORA))
                .thenReturn(Mono.just(AHORA.minusMinutes(3)));

        StepVerifier.create(regla.evaluar(detenidoA(LEJOS, 0d))).verifyComplete();
    }

    @Test
    void moverseReiniciaLaMarca() {
        StepVerifier.create(regla.evaluar(detenidoA(LEJOS, 40d))).verifyComplete();

        verify(ventanas).reiniciar(vehicleId, LONG_STOP);
    }

    @Test
    void sinTiempoMinimoNoSeEvalua() {
        var sinX =
                new LongStopRule(
                        entregas, ventanas, ReglasDePrueba.con(ReglasDePrueba.longStop(null)));

        StepVerifier.create(sinX.evaluar(detenidoA(LEJOS, 0d))).verifyComplete();
        verifyNoInteractions(entregas, ventanas);
    }

    @Test
    void cesaAlMoverseYNoMientrasSigaDetenido() {
        var enMarcha = new PosicionEvaluada(vehicleId, AHORA, -12.0, -77.0, 30d);
        var detenido = new PosicionEvaluada(vehicleId, AHORA, -12.0, -77.0, 0d);
        var sinVelocidad = new PosicionEvaluada(vehicleId, AHORA, -12.0, -77.0, null);

        StepVerifier.create(regla.cesa(enMarcha)).expectNext(true).verifyComplete();
        StepVerifier.create(regla.cesa(detenido)).expectNext(false).verifyComplete();
        StepVerifier.create(regla.cesa(sinVelocidad)).expectNext(false).verifyComplete();
    }

    @Test
    void elMotivoLlevaLosMinutosDetenidoElMinimoYElLugar() {
        var posicion = detenidoA(LEJOS, 0d);
        when(ventanas.inicioDeParada(vehicleId, AHORA))
                .thenReturn(Mono.just(AHORA.minusSeconds(690)));

        StepVerifier.create(regla.evaluar(posicion))
                .assertNext(
                        c ->
                                assertThat(c.motivo())
                                        .isEqualTo(
                                                MotivoDeAlerta.en(posicion.punto())
                                                        .conMedida(11.5, 10d)))
                .verifyComplete();
    }
}
