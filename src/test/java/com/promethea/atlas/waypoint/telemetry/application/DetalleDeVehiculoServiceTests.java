package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.RangoDeRecorrido;
import com.promethea.atlas.waypoint.telemetry.domain.RangoInvalidoException;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoInexistenteException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** El caso de uso con los tres puertos simulados y la hora fija. */
class DetalleDeVehiculoServiceTests {

    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private final UUID id = UUID.randomUUID();
    private final FichasDeVehiculos fichas = mock(FichasDeVehiculos.class);
    private final ConsultaDePosiciones posiciones = mock(ConsultaDePosiciones.class);
    private final AlertasPorVehiculo alertas = mock(AlertasPorVehiculo.class);
    private final FichaDeVehiculo ficha =
            new FichaDeVehiculo(id, "ABC123", "VAN", new BigDecimal("1000"), "IDLE", null, null);
    private DetalleDeVehiculoService service;

    @BeforeEach
    void preparar() {
        DetalleProperties propiedades = new DetalleProperties(Duration.ofHours(2), null, null);
        Clock reloj = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC);
        service = new DetalleDeVehiculoService(fichas, posiciones, alertas, propiedades, reloj);
        when(fichas.buscar(id)).thenReturn(Mono.just(ficha));
    }

    private Position posicion() {
        return Position.deTelemetria(
                id, AHORA, new BigDecimal("4.71"), new BigDecimal("-74.07"), null, null);
    }

    @Test
    void detalleConLaUltimaPosicion() {
        Position ultima = posicion();
        when(posiciones.ultima(id)).thenReturn(Mono.just(ultima));

        StepVerifier.create(service.detalle(id))
                .assertNext(
                        d -> {
                            assertThat(d.ficha()).isEqualTo(ficha);
                            assertThat(d.ultimaPosicion()).isEqualTo(ultima);
                        })
                .verifyComplete();
    }

    @Test
    void vehiculoSinTelemetriaTraeLaPosicionVacia() {
        when(posiciones.ultima(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.detalle(id))
                .assertNext(
                        d -> {
                            assertThat(d.ficha()).isEqualTo(ficha);
                            assertThat(d.ultimaPosicion()).isNull();
                        })
                .verifyComplete();
    }

    @Test
    void vehiculoInexistenteDa404() {
        when(fichas.buscar(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.detalle(id))
                .expectError(VehiculoInexistenteException.class)
                .verify();
        StepVerifier.create(service.recorrido(id, null, null))
                .expectError(VehiculoInexistenteException.class)
                .verify();
        StepVerifier.create(service.alertas(id))
                .expectError(VehiculoInexistenteException.class)
                .verify();
    }

    @Test
    void sinRangoPideLasUltimasDosHoras() {
        when(posiciones.recorrido(any(), any(), anyInt())).thenReturn(Flux.empty());

        StepVerifier.create(service.recorrido(id, null, null))
                .assertNext(r -> assertThat(r.puntos()).isEmpty())
                .verifyComplete();

        ArgumentCaptor<RangoDeRecorrido> rango = ArgumentCaptor.forClass(RangoDeRecorrido.class);
        verify(posiciones).recorrido(eq(id), rango.capture(), eq(Integer.MAX_VALUE));
        assertThat(rango.getValue().desde()).isEqualTo(AHORA.minusHours(2));
        assertThat(rango.getValue().hasta()).isEqualTo(AHORA);
    }

    @Test
    void rangoInvertidoNoConsulta() {
        StepVerifier.create(service.recorrido(id, AHORA, AHORA.minusHours(1)))
                .expectError(RangoInvalidoException.class)
                .verify();

        verify(posiciones, never()).recorrido(any(), any(), anyInt());
    }

    @Test
    void lasAlertasSonLasDelPuerto() {
        AlertaDelVehiculo a =
                new AlertaDelVehiculo(UUID.randomUUID(), "SPEEDING", "HIGH", "ACTIVE", AHORA, null);
        AlertaDelVehiculo b =
                new AlertaDelVehiculo(
                        UUID.randomUUID(),
                        "LONG_STOP",
                        "LOW",
                        "RESOLVED",
                        AHORA.minusHours(1),
                        AHORA);
        when(alertas.delVehiculo(id)).thenReturn(Flux.just(a, b));

        StepVerifier.create(service.alertas(id)).expectNext(a, b).verifyComplete();
    }
}
