package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.domain.TipoDeEventoDeFlota;
import com.promethea.atlas.waypoint.telemetry.infrastructure.messaging.SinkDeFlotaEnMemoria;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

/** El caso de uso con un sink real en memoria, sin Spring. */
class StreamDeFlotaTests {

    private static final Duration TOPE = Duration.ofSeconds(5);

    private final SinkDeFlotaEnMemoria sink = new SinkDeFlotaEnMemoria();
    private final StreamDeFlota stream = new StreamDeFlota(sink);

    private void publicar(int veces) {
        for (int i = 0; i < veces; i++) {
            sink.publicar(
                    EventoDeFlota.nuevo(
                            TipoDeEventoDeFlota.POSICION, UUID.randomUUID(), Map.of("lat", i)));
        }
    }

    @Test
    void sinLastEventIdEntregaLoQueLlegaDesdeAhora() {
        publicar(1);

        StepVerifier.create(stream.abrir(null))
                .then(() -> publicar(1))
                .expectNextMatches(evento -> evento.id() == 2)
                .thenCancel()
                .verify(TOPE);
    }

    @Test
    void conLastEventIdNoRepiteLoYaVisto() {
        publicar(7);

        StepVerifier.create(stream.abrir(5L))
                .expectNextMatches(evento -> evento.id() == 6)
                .expectNextMatches(evento -> evento.id() == 7)
                .expectNoEvent(Duration.ofMillis(200))
                .thenCancel()
                .verify(TOPE);
    }

    @Test
    void unClienteLentoRecibeElUltimo() {
        StepVerifier.create(stream.degradar(sink.suscribir(null)), 0)
                .then(() -> publicar(5))
                .thenRequest(1)
                .expectNextMatches(evento -> evento.id() == 5)
                .thenCancel()
                .verify(TOPE);
    }
}
