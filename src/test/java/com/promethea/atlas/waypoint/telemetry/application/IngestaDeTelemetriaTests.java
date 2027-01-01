package com.promethea.atlas.waypoint.telemetry.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.DeteccionDeAlertas;
import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import com.promethea.atlas.waypoint.alert.application.LimiteVigente;
import com.promethea.atlas.waypoint.delivery.application.CicloDeEntregaService;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.VehiculoDesconocidoException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class IngestaDeTelemetriaTests {

    private final FlotaConocida flota = mock(FlotaConocida.class);
    private final HistorialDePosiciones historial = mock(HistorialDePosiciones.class);
    private final UltimasPosiciones cache = mock(UltimasPosiciones.class);
    private final EventosDeFlota eventos = mock(EventosDeFlota.class);
    private final DeteccionDeAlertas alertas = mock(DeteccionDeAlertas.class);
    private final CicloDeEntregaService entregas = mock(CicloDeEntregaService.class);
    private final LimiteVigente limites = mock(LimiteVigente.class);
    private final IngestaDeTelemetria ingesta =
            new IngestaDeTelemetria(
                    flota,
                    historial,
                    cache,
                    eventos,
                    alertas,
                    entregas,
                    new LimitesDePosiciones(limites));

    private final Position posicion =
            Position.deTelemetria(
                    UUID.randomUUID(),
                    OffsetDateTime.parse("2026-12-15T10:00:00Z"),
                    new BigDecimal("-12.05"),
                    new BigDecimal("-77.04"),
                    new BigDecimal("40"),
                    (short) 90);

    @BeforeEach
    void preparar() {
        when(flota.existe(any())).thenReturn(Mono.just(true));
        when(cache.guardarSiEsMasNueva(any())).thenReturn(Mono.just(true));
        when(alertas.evaluar(any())).thenReturn(Mono.empty());
        when(entregas.alLlegarPosicion(any())).thenReturn(Mono.empty());
        when(limites.en(any(), anyDouble(), anyDouble()))
                .thenReturn(Mono.just(new LimiteEnPunto(50, "Quito Norte", true)));
    }

    @Test
    void elEventoLlevaElLimiteDeVelocidadYLaZonaQueLoPone() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
        verify(eventos)
                .publicar(
                        argThat(
                                e ->
                                        e.datos().get("speedLimitKmh").equals(50)
                                                && e.datos()
                                                        .get("speedLimitZone")
                                                        .equals("Quito Norte")));
    }

    @Test
    void siElLimiteFallaLaPosicionSePublicaSinLimite() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));
        when(limites.en(any(), anyDouble(), anyDouble()))
                .thenReturn(Mono.error(new IllegalStateException("db")));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
        verify(eventos)
                .publicar(
                        argThat(
                                e ->
                                        e.datos().containsKey("speedKmh")
                                                && !e.datos().containsKey("speedLimitKmh")
                                                && !e.datos().containsKey("speedLimitZone")));
    }

    @Test
    void laLecturaNuevaSeAvisaAlCicloDeLaEntrega() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
        verify(entregas)
                .alLlegarPosicion(
                        argThat(
                                p ->
                                        p.vehicleId().equals(posicion.vehicleId())
                                                && p.ts().equals(posicion.ts())));
    }

    @Test
    void unFalloDelCicloDeLaEntregaNoTumbaLaIngesta() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));
        when(entregas.alLlegarPosicion(any()))
                .thenReturn(Mono.error(new IllegalStateException("db")));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
    }

    @Test
    void unaDuplicadaNoSeAvisaAlCicloDeLaEntrega() {
        when(historial.guardar(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.DUPLICADA)
                .verifyComplete();
        verify(entregas, never()).alLlegarPosicion(any());
    }

    @Test
    void aceptaUnaLecturaNueva() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
    }

    @Test
    void laLecturaNuevaPasaPorLaDeteccionDeAlertas() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
        verify(alertas)
                .evaluar(
                        argThat(
                                evaluada ->
                                        evaluada.vehicleId().equals(posicion.vehicleId())
                                                && evaluada.speedKmh() == 40d));
    }

    @Test
    void unFalloDeLaDeteccionNoTumbaLaIngesta() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));
        when(alertas.evaluar(any())).thenReturn(Mono.error(new IllegalStateException("redis")));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
    }

    @Test
    void unDuplicadoNoPasaPorLaDeteccionDeAlertas() {
        when(historial.guardar(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.DUPLICADA)
                .verifyComplete();
        verify(alertas, never()).evaluar(any());
    }

    @Test
    void unDuplicadoNoEsUnError() {
        when(historial.guardar(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.DUPLICADA)
                .verifyComplete();
    }

    @Test
    void vehiculoDesconocidoNoSeGuarda() {
        when(flota.existe(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectError(VehiculoDesconocidoException.class)
                .verify();
        verify(historial, never()).guardar(any());
    }

    @Test
    void siLaBaseFallaElErrorSale() {
        when(historial.guardar(any()))
                .thenReturn(Mono.error(new IllegalStateException("sin conexión")));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectError(IllegalStateException.class)
                .verify();
    }

    @Test
    void posicionNuevaSePublica() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
        verify(eventos)
                .publicar(
                        argThat(
                                evento ->
                                        evento.tipo() == TipoDeEventoDeFlota.POSICION
                                                && evento.vehicleId().equals(posicion.vehicleId())
                                                && evento.datos().containsKey("lat")
                                                && Short.valueOf((short) 90)
                                                        .equals(evento.datos().get("headingDeg"))));
    }

    @Test
    void posicionViejaNoSePublica() {
        when(historial.guardar(any())).thenReturn(Mono.just(true));
        when(cache.guardarSiEsMasNueva(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.ACEPTADA)
                .verifyComplete();
        verify(eventos, never()).publicar(any());
    }

    @Test
    void duplicadaNoTocaRedis() {
        when(historial.guardar(any())).thenReturn(Mono.just(false));

        StepVerifier.create(ingesta.ingerir(posicion))
                .expectNext(ResultadoDeIngesta.DUPLICADA)
                .verifyComplete();
        verify(cache, never()).guardarSiEsMasNueva(any());
    }
}
