package com.promethea.atlas.waypoint.common;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

class ProblemDetailsHandlerTests {

    @RestController
    static class Controlador {
        @GetMapping("/cosas/{id}")
        String cosa(@PathVariable UUID id) {
            return id.toString();
        }

        @GetMapping("/fallo")
        String fallo() {
            throw new IllegalStateException("Falta la regla PICO_Y_PLACA");
        }

        @GetMapping("/prohibido")
        String prohibido() {
            throw new AccessDeniedException("no");
        }
    }

    private final WebTestClient cliente =
            WebTestClient.bindToController(new Controlador())
                    .controllerAdvice(new ProblemDetailsHandler())
                    .build();

    @Test
    void unDatoMalEscritoNoMuestraTiposNiTextosEnIngles() {
        cliente.get()
                .uri("/cosas/abc")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo(
                        "No pudimos procesar la solicitud. Revisa los datos e inténtalo de nuevo.");
    }

    @Test
    void unMetodoNoAdmitidoRespondeEnEspanol() {
        cliente.post()
                .uri("/fallo")
                .exchange()
                .expectStatus()
                .isEqualTo(405)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo("Esta acción no está disponible.");
    }

    @Test
    void unFalloInesperadoNoMuestraLaCausa() {
        cliente.get()
                .uri("/fallo")
                .exchange()
                .expectStatus()
                .isEqualTo(500)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo("Algo falló de nuestro lado. Inténtalo de nuevo en unos minutos.");
    }
}
