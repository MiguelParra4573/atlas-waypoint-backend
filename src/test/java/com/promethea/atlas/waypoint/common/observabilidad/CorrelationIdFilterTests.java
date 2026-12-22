package com.promethea.atlas.waypoint.common.observabilidad;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.reactive.server.WebTestClient;

/** El filtro del correlationId, por HTTP y con la aplicación completa. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "logging.level.org.springframework.security=DEBUG")
@AutoConfigureWebTestClient
@ExtendWith(OutputCaptureExtension.class)
class CorrelationIdFilterTests {

    private static final String RUTA = "/actuator/health";

    @Autowired WebTestClient client;

    @Test
    void siNoLlegaGeneraUno() {
        String id =
                client.get()
                        .uri(RUTA)
                        .exchange()
                        .expectHeader()
                        .exists(CorrelationId.CABECERA_HTTP)
                        .returnResult(String.class)
                        .getResponseHeaders()
                        .getFirst(CorrelationId.CABECERA_HTTP);

        assertThat(CorrelationId.esValido(id)).isTrue();
    }

    @Test
    void respetaElQueLlega() {
        client.get()
                .uri(RUTA)
                .header(CorrelationId.CABECERA_HTTP, "pedido-42")
                .exchange()
                .expectHeader()
                .valueEquals(CorrelationId.CABECERA_HTTP, "pedido-42");
    }

    @Test
    void unIdInvalidoSeReemplaza() {
        String id =
                client.get()
                        .uri(RUTA)
                        .header(CorrelationId.CABECERA_HTTP, "a b c")
                        .exchange()
                        .returnResult(String.class)
                        .getResponseHeaders()
                        .getFirst(CorrelationId.CABECERA_HTTP);

        assertThat(id).isNotEqualTo("a b c");
        assertThat(CorrelationId.esValido(id)).isTrue();
    }

    @Test
    void elIdApareceEnElLog(CapturedOutput salida) {
        client.get().uri("/no-existe").header(CorrelationId.CABECERA_HTTP, "rastro-7").exchange();

        assertThat(salida.getOut()).contains("[rastro-7]");
    }
}
