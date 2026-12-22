package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.telemetry.application.IngestaProperties;
import java.time.Duration;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.springframework.util.backoff.BackOffExecution;

/** G-WPT-020: las propiedades de la ingesta se traducen al backoff del manejador de errores. */
class KafkaIngestaConfigTests {

    private static IngestaProperties con(int reintentos, long inicialMs, long maximoMs) {
        return new IngestaProperties(
                reintentos,
                Duration.ofMillis(inicialMs),
                Duration.ofMillis(maximoMs),
                Duration.ZERO);
    }

    private static long[] esperas(IngestaProperties propiedades) {
        BackOffExecution ejecucion = KafkaIngestaConfig.backOff(propiedades).start();
        return LongStream.generate(ejecucion::nextBackOff)
                .limit(5)
                .takeWhile(espera -> espera != BackOffExecution.STOP)
                .toArray();
    }

    @Test
    void sinBackoffInicialReintentaDeInmediatoElNumeroDeVeces() {
        assertThat(esperas(con(2, 0, 0))).containsExactly(0L, 0L);
    }

    @Test
    void conBackoffInicialLaEsperaSeDuplicaHastaElMaximo() {
        assertThat(esperas(con(4, 100, 300))).containsExactly(100L, 200L, 300L, 300L);
    }

    @Test
    void unMaximoMenorQueElInicialSeIgnora() {
        assertThat(esperas(con(2, 100, 10))).containsExactly(100L, 100L);
    }

    @Test
    void sinReintentosNoEspera() {
        assertThat(esperas(con(0, 100, 300))).isEmpty();
    }
}
