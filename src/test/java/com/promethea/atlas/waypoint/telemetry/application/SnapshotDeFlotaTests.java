package com.promethea.atlas.waypoint.telemetry.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/**
 * El caso de uso con los dos puertos simulados: Redis primero, Postgres solo si Redis está vacío.
 */
class SnapshotDeFlotaTests {

    private final UltimasPosiciones cache = mock(UltimasPosiciones.class);
    private final UltimasDelHistorial historial = mock(UltimasDelHistorial.class);
    private final SnapshotDeFlota servicio =
            new SnapshotDeFlota(cache, new ReconstruccionDeUltimas(cache, historial));

    private static UltimaPosicion posicion() {
        return new UltimaPosicion(
                UUID.randomUUID(),
                OffsetDateTime.parse("2026-12-15T10:00:00Z"),
                new BigDecimal("-12.05"),
                new BigDecimal("-77.04"),
                new BigDecimal("40.0"),
                (short) 90);
    }

    @Test
    void conCacheNoTocaPostgres() {
        UltimaPosicion a = posicion();
        UltimaPosicion b = posicion();
        when(cache.todas()).thenReturn(Flux.just(a, b));

        StepVerifier.create(servicio.snapshot()).expectNext(List.of(a, b)).verifyComplete();

        verify(historial, never()).ultimaPorVehiculo();
    }

    @Test
    void cacheVaciaReconstruyeYRepuebla() {
        UltimaPosicion a = posicion();
        UltimaPosicion b = posicion();
        when(cache.todas()).thenReturn(Flux.empty());
        when(historial.ultimaPorVehiculo()).thenReturn(Flux.just(a, b));
        when(cache.guardarTodas(any())).thenReturn(Mono.empty());

        StepVerifier.create(servicio.snapshot()).expectNext(List.of(a, b)).verifyComplete();

        verify(cache).guardarTodas(List.of(a, b));
    }

    @Test
    void nadiePublicoNuncaDaListaVacia() {
        when(cache.todas()).thenReturn(Flux.empty());
        when(historial.ultimaPorVehiculo()).thenReturn(Flux.empty());
        when(cache.guardarTodas(any())).thenReturn(Mono.empty());

        StepVerifier.create(servicio.snapshot()).expectNext(List.of()).verifyComplete();
    }

    @Test
    void siPostgresFallaElErrorSale() {
        when(cache.todas()).thenReturn(Flux.empty());
        when(historial.ultimaPorVehiculo())
                .thenReturn(Flux.error(new IllegalStateException("sin base")));

        StepVerifier.create(servicio.snapshot()).expectError(IllegalStateException.class).verify();

        verify(cache, never()).guardarTodas(any());
    }
}
