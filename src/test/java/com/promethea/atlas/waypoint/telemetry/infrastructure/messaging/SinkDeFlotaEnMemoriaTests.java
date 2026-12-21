package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import reactor.core.Disposable;
import reactor.test.StepVerifier;

/** El sink en memoria, sin Spring. Cada prueba crea el suyo, así los ids empiezan en 1. */
class SinkDeFlotaEnMemoriaTests {

    private static final Duration TOPE = Duration.ofSeconds(5);

    private final SinkDeFlotaEnMemoria sink = new SinkDeFlotaEnMemoria();

    private static EventoDeFlota evento() {
        return EventoDeFlota.nuevo(
                TipoDeEventoDeFlota.POSICION, UUID.randomUUID(), Map.of("lat", 1));
    }

    @Test
    void cadaEventoLlevaUnIdCreciente() {
        StepVerifier.create(sink.suscribir(null))
                .then(
                        () -> {
                            sink.publicar(evento());
                            sink.publicar(evento());
                            sink.publicar(evento());
                        })
                .expectNextMatches(evento -> evento.id() == 1)
                .expectNextMatches(evento -> evento.id() == 2)
                .expectNextMatches(evento -> evento.id() == 3)
                .thenCancel()
                .verify(TOPE);
    }

    @Test
    void dosSuscriptoresRecibenLoMismo() {
        List<EventoDeFlota> primera = new CopyOnWriteArrayList<>();
        List<EventoDeFlota> segunda = new CopyOnWriteArrayList<>();
        Disposable a = sink.suscribir(null).subscribe(primera::add);
        Disposable b = sink.suscribir(null).subscribe(segunda::add);

        sink.publicar(evento());
        sink.publicar(evento());
        a.dispose();
        b.dispose();

        assertThat(primera).hasSize(2).isEqualTo(segunda);
    }

    @Test
    void unSuscriptorLentoNoFrenaAlPublicador() {
        List<EventoDeFlota> normal = new CopyOnWriteArrayList<>();
        Disposable rapido = sink.suscribir(null).subscribe(normal::add);
        AtomicReference<Duration> tardo = new AtomicReference<>();

        StepVerifier.create(sink.suscribir(null), 0)
                .then(
                        () -> {
                            long inicio = System.nanoTime();
                            for (int i = 0; i < 1000; i++) {
                                sink.publicar(evento());
                            }
                            tardo.set(Duration.ofNanos(System.nanoTime() - inicio));
                        })
                .thenCancel()
                .verify(TOPE);
        rapido.dispose();

        assertThat(tardo.get()).isLessThan(Duration.ofSeconds(1));
        assertThat(normal).hasSize(1000);
    }

    @Test
    void sinSuscriptoresNoFalla() {
        assertThatCode(() -> sink.publicar(evento())).doesNotThrowAnyException();

        StepVerifier.create(sink.suscribir(null))
                .then(() -> sink.publicar(evento()))
                .expectNextMatches(evento -> evento.id() == 2)
                .thenCancel()
                .verify(TOPE);
    }

    @Test
    void reconectarReenviaLoPublicadoEnLaVentana() {
        sink.publicar(evento());
        sink.publicar(evento());
        sink.publicar(evento());

        StepVerifier.create(sink.suscribir(1L))
                .expectNextMatches(evento -> evento.id() == 2)
                .expectNextMatches(evento -> evento.id() == 3)
                .then(() -> sink.publicar(evento()))
                .expectNextMatches(evento -> evento.id() == 4)
                .thenCancel()
                .verify(TOPE);
    }

    @Test
    void fueraDeLaVentanaNoSeReenvia() throws InterruptedException {
        var corto = new SinkDeFlotaEnMemoria(Duration.ofSeconds(1));
        corto.publicar(evento());

        Thread.sleep(2000);

        StepVerifier.create(corto.suscribir(0L))
                .then(() -> corto.publicar(evento()))
                .expectNextMatches(evento -> evento.id() == 2)
                .thenCancel()
                .verify(TOPE);
    }
}
