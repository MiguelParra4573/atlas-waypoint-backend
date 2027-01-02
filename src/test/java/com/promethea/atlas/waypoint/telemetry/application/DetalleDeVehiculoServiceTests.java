package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import com.promethea.atlas.waypoint.alert.application.LimiteVigente;
import com.promethea.atlas.waypoint.kpi.application.KilometrosRecorridos;
import com.promethea.atlas.waypoint.kpi.application.KpisProperties;
import com.promethea.atlas.waypoint.telemetry.domain.CorteDeSenal;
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
import java.util.List;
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
    private final LimiteVigente limites = mock(LimiteVigente.class);
    private final FichaDeVehiculo ficha =
            new FichaDeVehiculo(
                    id, "ABC123", "VAN", "Furgoneta", new BigDecimal("1000"), "IDLE", null, null);
    private final KilometrosRecorridos kilometros =
            new KilometrosRecorridos(new KpisProperties(ZoneOffset.UTC, Duration.ofDays(31), 200));
    private DetalleDeVehiculoService service;

    @BeforeEach
    void preparar() {
        DetalleProperties propiedades = new DetalleProperties(Duration.ofHours(2), null, null, 5);
        Clock reloj = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC);
        service =
                new DetalleDeVehiculoService(
                        fichas,
                        posiciones,
                        alertas,
                        new LimitesDePosiciones(limites),
                        kilometros,
                        propiedades,
                        reloj);
        when(fichas.buscar(id)).thenReturn(Mono.just(ficha));
        when(limites.en(id, 4.71, -74.07))
                .thenReturn(Mono.just(new LimiteEnPunto(50, "Quito Norte", true)));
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
                            assertThat(d.limite().limiteKmh()).isEqualTo(50);
                            assertThat(d.limite().zonaDelLimite()).isEqualTo("Quito Norte");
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
                            assertThat(d.limite()).isNull();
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
        StepVerifier.create(service.alertas(id, EstadosDeAlerta.TODAS))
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

    private static final AlertaDelVehiculo.Motivo SIN_MOTIVO =
            new AlertaDelVehiculo.Motivo(null, null, null, null, null);

    @Test
    void lasAlertasSonLasDelPuerto() {
        AlertaDelVehiculo a =
                new AlertaDelVehiculo(
                        UUID.randomUUID(),
                        "SPEEDING",
                        "HIGH",
                        "ACTIVE",
                        AHORA,
                        null,
                        null,
                        null,
                        SIN_MOTIVO);
        AlertaDelVehiculo b =
                new AlertaDelVehiculo(
                        UUID.randomUUID(),
                        "LONG_STOP",
                        "LOW",
                        "RESOLVED",
                        AHORA.minusHours(1),
                        AHORA,
                        null,
                        null,
                        SIN_MOTIVO);
        when(alertas.delVehiculo(id, EstadosDeAlerta.TODAS)).thenReturn(Flux.just(a, b));

        StepVerifier.create(service.alertas(id, EstadosDeAlerta.TODAS))
                .expectNext(a, b)
                .verifyComplete();
    }

    @Test
    void conMasPuntosQueElTopeLosReduceYLoAvisa() {
        var propiedades = new DetalleProperties(Duration.ofHours(2), Duration.ofHours(24), 10, 5);
        var reloj = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC);
        var conTope =
                new DetalleDeVehiculoService(
                        fichas,
                        posiciones,
                        alertas,
                        new LimitesDePosiciones(limites),
                        kilometros,
                        propiedades,
                        reloj);
        List<Position> recta = new java.util.ArrayList<>();
        for (int i = 0; i < 100; i++) {
            recta.add(
                    Position.deTelemetria(
                            id,
                            AHORA.minusSeconds(100 - i),
                            new BigDecimal("4.0")
                                    .add(new BigDecimal("0.0001").multiply(BigDecimal.valueOf(i))),
                            new BigDecimal("-74.0"),
                            null,
                            null));
        }
        when(posiciones.recorrido(any(), any(), anyInt())).thenReturn(Flux.fromIterable(recta));

        StepVerifier.create(conTope.recorrido(id, null, null))
                .assertNext(
                        r -> {
                            assertThat(r.reducido()).isTrue();
                            assertThat(r.puntosOriginales()).isEqualTo(100);
                            assertThat(r.puntos())
                                    .containsExactly(recta.getFirst(), recta.getLast());
                        })
                .verifyComplete();
    }

    @Test
    void sinSuperarElTopeNoReduce() {
        when(posiciones.recorrido(any(), any(), anyInt())).thenReturn(Flux.just(posicion()));

        StepVerifier.create(service.recorrido(id, null, null))
                .assertNext(
                        r -> {
                            assertThat(r.reducido()).isFalse();
                            assertThat(r.puntosOriginales()).isEqualTo(1);
                        })
                .verifyComplete();
    }

    private Position lectura(int segundos, String lat) {
        return Position.deTelemetria(
                id,
                AHORA.minusHours(1).plusSeconds(segundos),
                new BigDecimal(lat),
                new BigDecimal("-74.0"),
                null,
                null);
    }

    @Test
    void sinPuntosNiDistanciaNiCortes() {
        when(posiciones.recorrido(any(), any(), anyInt())).thenReturn(Flux.empty());

        StepVerifier.create(service.recorrido(id, null, null))
                .assertNext(
                        r -> {
                            assertThat(r.distanciaKm()).isZero();
                            assertThat(r.cortes()).isEmpty();
                        })
                .verifyComplete();
    }

    @Test
    void laDistanciaNoSumaElCorteNiElSaltoDeGps() {
        // 0.01° de latitud son 1.11 km. El tercer punto llega tras un corte y el último es un
        // salto imposible en un minuto.
        when(posiciones.recorrido(any(), any(), anyInt()))
                .thenReturn(
                        Flux.just(
                                lectura(0, "4.00"),
                                lectura(60, "4.01"),
                                lectura(600, "4.05"),
                                lectura(660, "4.06"),
                                lectura(720, "5.00")));

        StepVerifier.create(service.recorrido(id, null, null))
                .assertNext(
                        r -> {
                            assertThat(r.distanciaKm()).isEqualTo(2.2);
                            assertThat(r.cortes())
                                    .containsExactly(
                                            new CorteDeSenal(
                                                    AHORA.minusHours(1).plusSeconds(60),
                                                    AHORA.minusHours(1).plusSeconds(600)));
                        })
                .verifyComplete();
    }
}
