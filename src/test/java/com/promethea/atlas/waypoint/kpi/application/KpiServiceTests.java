package com.promethea.atlas.waypoint.kpi.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.kpi.domain.CumplimientoDeEntregas;
import com.promethea.atlas.waypoint.kpi.domain.Kpis;
import com.promethea.atlas.waypoint.kpi.domain.MuestraDePosicion;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import com.promethea.atlas.waypoint.kpi.domain.ResumenDeAlertas;
import com.promethea.atlas.waypoint.kpi.domain.UtilizacionDeFlota;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** El caso de uso con los puertos simulados y la hora fija. */
class KpiServiceTests {

    private static final Instant AHORA = Instant.parse("2026-12-15T12:00:00Z");
    private static final OffsetDateTime AHORA_UTC = AHORA.atOffset(ZoneOffset.UTC);
    private static final RangoDeKpis RANGO =
            new RangoDeKpis(
                    OffsetDateTime.parse("2026-12-15T00:00:00Z"),
                    OffsetDateTime.parse("2026-12-16T00:00:00Z"));

    private static final ResumenDeAlertas ALERTAS = new ResumenDeAlertas(7, 1, 4.5);

    private EntregasCerradas entregas;
    private HistorialDeMovimiento historial;
    private FlotaOperativa flota;
    private EntregasAtrasadas atrasadas;
    private AlertasDelRango alertas;
    private CacheDeKpis cache;
    private KpiService service;

    @BeforeEach
    void setUp() {
        entregas = mock(EntregasCerradas.class);
        historial = mock(HistorialDeMovimiento.class);
        flota = mock(FlotaOperativa.class);
        atrasadas = mock(EntregasAtrasadas.class);
        alertas = mock(AlertasDelRango.class);
        cache = mock(CacheDeKpis.class);
        service =
                new KpiService(
                        entregas,
                        historial,
                        flota,
                        atrasadas,
                        alertas,
                        cache,
                        Clock.fixed(AHORA, ZoneOffset.UTC),
                        new KpisProperties(
                                ZoneId.of("America/Guayaquil"), Duration.ofDays(31), 200));
        UUID vehiculo = UUID.randomUUID();
        OffsetDateTime inicio = OffsetDateTime.parse("2026-12-15T10:00:00Z");
        when(entregas.cumplimiento(RANGO)).thenReturn(Mono.just(new CumplimientoDeEntregas(3, 4)));
        when(historial.muestras(RANGO))
                .thenReturn(
                        Flux.just(
                                new MuestraDePosicion(vehiculo, inicio, 4.7, -74.0, 0.0),
                                new MuestraDePosicion(
                                        vehiculo, inicio.plusMinutes(1), 4.7, -74.0, 40.0)));
        when(flota.utilizacion()).thenReturn(Mono.just(new UtilizacionDeFlota(2, 5)));
        when(atrasadas.contar()).thenReturn(Mono.just(2L));
        when(alertas.resumen(RANGO)).thenReturn(Mono.just(ALERTAS));
        when(cache.leer(RANGO)).thenReturn(Mono.empty());
        when(cache.guardar(any(), any())).thenReturn(Mono.empty());
    }

    @Test
    void sinCacheCalculaYGuarda() {
        StepVerifier.create(service.consultar(RANGO))
                .assertNext(
                        kpis -> {
                            assertThat(kpis.rango()).isEqualTo(RANGO);
                            assertThat(kpis.entregas()).isEqualTo(new CumplimientoDeEntregas(3, 4));
                            assertThat(kpis.kmRecorridos()).isZero();
                            assertThat(kpis.tiempoDetenido()).isEqualTo(Duration.ofMinutes(1));
                            assertThat(kpis.utilizacion()).isEqualTo(new UtilizacionDeFlota(2, 5));
                            assertThat(kpis.entregasAtrasadas()).isEqualTo(2);
                            assertThat(kpis.alertas()).isEqualTo(ALERTAS);
                            assertThat(kpis.calculadoEn()).isEqualTo(AHORA_UTC);
                            verify(cache).guardar(kpis, Duration.ofSeconds(30));
                        })
                .verifyComplete();
    }

    @Test
    void conCacheNoAgregaNada() {
        Kpis guardados =
                new Kpis(
                        RANGO,
                        new CumplimientoDeEntregas(1, 1),
                        0,
                        Duration.ZERO,
                        new UtilizacionDeFlota(1, 1),
                        0,
                        ALERTAS,
                        AHORA_UTC.minusSeconds(10));
        when(cache.leer(RANGO)).thenReturn(Mono.just(guardados));

        StepVerifier.create(service.consultar(RANGO)).expectNext(guardados).verifyComplete();

        verifyNoInteractions(entregas, historial, flota, atrasadas, alertas);
        verify(cache, never()).guardar(any(), any());
    }

    @Test
    void todosUsanElMismoRango() {
        service.consultar(RANGO).block();

        verify(entregas).cumplimiento(RANGO);
        verify(historial).muestras(RANGO);
        verify(alertas).resumen(RANGO);
    }

    @Test
    void siLaBaseFallaElErrorSale() {
        when(entregas.cumplimiento(RANGO))
                .thenReturn(Mono.error(new IllegalStateException("sin conexión")));

        StepVerifier.create(service.consultar(RANGO))
                .expectError(IllegalStateException.class)
                .verify();

        verify(cache, never()).guardar(any(), any());
    }
}
