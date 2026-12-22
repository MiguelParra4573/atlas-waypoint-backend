package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;

/**
 * G-WPT-009 y G-WPT-038: la reconstrucción corre una sola vez aunque la pidan varios a la vez, y no
 * pisa una posición más nueva que ya esté en Redis.
 */
class ReconstruccionDeUltimasTests {

    private static final OffsetDateTime T0 = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    private static UltimaPosicion en(UUID vehiculo, int minutos) {
        return new UltimaPosicion(
                vehiculo,
                T0.plusMinutes(minutos),
                new BigDecimal("-12.05"),
                new BigDecimal("-77.04"),
                new BigDecimal("40.0"),
                (short) 90);
    }

    /** Un Redis en memoria con la misma regla de la escritura condicional por ts. */
    private static final class CacheEnMemoria implements UltimasPosiciones {
        final Map<UUID, UltimaPosicion> claves = new ConcurrentHashMap<>();

        @Override
        public Flux<UltimaPosicion> todas() {
            return Flux.fromIterable(claves.values());
        }

        @Override
        public Mono<Void> guardarTodas(List<UltimaPosicion> posiciones) {
            return Flux.fromIterable(posiciones).concatMap(this::guardarSiEsMasNueva).then();
        }

        @Override
        public Mono<Boolean> guardarSiEsMasNueva(UltimaPosicion posicion) {
            boolean[] guardada = {false};
            claves.merge(
                    posicion.vehicleId(),
                    posicion,
                    (actual, nueva) -> {
                        guardada[0] = nueva.ts().isAfter(actual.ts());
                        return guardada[0] ? nueva : actual;
                    });
            return Mono.just(guardada[0]);
        }
    }

    @Test
    void variasPeticionesALaVezComparteUnaSolaReconstruccion() {
        var cache = new CacheEnMemoria();
        var llamadas = new AtomicInteger();
        Sinks.Many<UltimaPosicion> lectura = Sinks.many().unicast().onBackpressureBuffer();
        UltimasDelHistorial historial =
                () -> {
                    llamadas.incrementAndGet();
                    return lectura.asFlux();
                };
        var servicio = new ReconstruccionDeUltimas(cache, historial);
        UltimaPosicion a = en(UUID.randomUUID(), 0);
        UltimaPosicion b = en(UUID.randomUUID(), 1);

        var primera = StepVerifier.create(servicio.reconstruir()).expectNext(List.of(a, b));
        var segunda = StepVerifier.create(servicio.reconstruir()).expectNext(List.of(a, b));
        var tercera = StepVerifier.create(servicio.reconstruir()).expectNext(List.of(a, b));
        var verificaciones =
                List.of(
                        primera.expectComplete(),
                        segunda.expectComplete(),
                        tercera.expectComplete());
        var corriendo = verificaciones.stream().map(v -> v.verifyLater()).toList();

        lectura.tryEmitNext(a);
        lectura.tryEmitNext(b);
        lectura.tryEmitComplete();
        corriendo.forEach(v -> v.verify());

        assertThat(llamadas).hasValue(1);
        assertThat(cache.claves).containsValues(a, b);
    }

    @Test
    void terminada_laSiguientePeticionEmpiezaOtra() {
        var llamadas = new AtomicInteger();
        UltimasDelHistorial historial =
                () -> {
                    llamadas.incrementAndGet();
                    return Flux.just(en(UUID.randomUUID(), 0));
                };
        var servicio = new ReconstruccionDeUltimas(new CacheEnMemoria(), historial);

        servicio.reconstruir().block();
        servicio.reconstruir().block();

        assertThat(llamadas).hasValue(2);
    }

    @Test
    void siFallaLaSiguientePeticionPuedeReintentar() {
        var llamadas = new AtomicInteger();
        UltimaPosicion a = en(UUID.randomUUID(), 0);
        UltimasDelHistorial historial =
                () ->
                        llamadas.incrementAndGet() == 1
                                ? Flux.error(new IllegalStateException("sin base"))
                                : Flux.just(a);
        var servicio = new ReconstruccionDeUltimas(new CacheEnMemoria(), historial);

        StepVerifier.create(servicio.reconstruir())
                .expectError(IllegalStateException.class)
                .verify();
        StepVerifier.create(servicio.reconstruir()).expectNext(List.of(a)).verifyComplete();
    }

    @Test
    void noPisaUnaPosicionMasNuevaQueYaEstabaEnRedis() {
        var cache = new CacheEnMemoria();
        UUID vehiculo = UUID.randomUUID();
        UUID otro = UUID.randomUUID();
        UltimaPosicion nuevaEnRedis = en(vehiculo, 10);
        cache.claves.put(vehiculo, nuevaEnRedis);
        UltimaPosicion viejaDePostgres = en(vehiculo, 5);
        UltimaPosicion delOtro = en(otro, 3);
        var servicio =
                new ReconstruccionDeUltimas(cache, () -> Flux.just(viejaDePostgres, delOtro));

        servicio.reconstruir().block();

        assertThat(cache.claves.get(vehiculo)).isEqualTo(nuevaEnRedis);
        assertThat(cache.claves.get(otro)).isEqualTo(delOtro);
    }

    @Test
    void alArrancarConRedisVacioReconstruye() {
        var cache = new CacheEnMemoria();
        UltimaPosicion a = en(UUID.randomUUID(), 0);
        var servicio = new ReconstruccionDeUltimas(cache, () -> Flux.just(a));

        StepVerifier.create(servicio.alArrancar()).verifyComplete();

        assertThat(cache.claves).containsValue(a);
    }

    @Test
    void alArrancarConAlgoEnRedisNoTocaPostgres() {
        var cache = new CacheEnMemoria();
        cache.claves.put(UUID.randomUUID(), en(UUID.randomUUID(), 0));
        UltimasDelHistorial historial = mock(UltimasDelHistorial.class);
        var servicio = new ReconstruccionDeUltimas(cache, historial);

        StepVerifier.create(servicio.alArrancar()).verifyComplete();

        verify(historial, never()).ultimaPorVehiculo();
    }

    @Test
    void alArrancarUnFalloSeAnotaYNoPropaga() {
        UltimasPosiciones cache = mock(UltimasPosiciones.class);
        UltimasDelHistorial historial = mock(UltimasDelHistorial.class);
        when(cache.todas()).thenReturn(Flux.empty());
        when(historial.ultimaPorVehiculo())
                .thenReturn(Flux.error(new IllegalStateException("sin base")));
        when(cache.guardarTodas(any())).thenReturn(Mono.empty());
        var servicio = new ReconstruccionDeUltimas(cache, historial);

        StepVerifier.create(servicio.alArrancar()).verifyComplete();
    }
}
