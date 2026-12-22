package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class VehicleTypeControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    private void crear(String code, String name) {
        client.post()
                .uri("/vehicle-types")
                .bodyValue(new VehicleTypeRequest(code, name))
                .exchange()
                .expectStatus()
                .isCreated();
    }

    @Test
    void altaDevuelve201ConLocationYElCuerpo() {
        client.post()
                .uri("/vehicle-types")
                .bodyValue(new VehicleTypeRequest(" bus ", "Autobús"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectHeader()
                .valueEquals("Location", "/vehicle-types/BUS")
                .expectBody()
                .jsonPath("$.code")
                .isEqualTo("BUS")
                .jsonPath("$.name")
                .isEqualTo("Autobús")
                .jsonPath("$.active")
                .isEqualTo(true);
    }

    @Test
    void codigoOnombreInvalidosDan422ConElCampo() {
        client.post()
                .uri("/vehicle-types")
                .bodyValue(new VehicleTypeRequest("a b", ""))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(campos -> assertThat(campos.toString()).contains("code", "name"));
    }

    @Test
    void codigoOnombreRepetidosDan409() {
        crear("BUS", "Autobús");

        client.post()
                .uri("/vehicle-types")
                .bodyValue(new VehicleTypeRequest("BUS", "Otro"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
        client.post()
                .uri("/vehicle-types")
                .bodyValue(new VehicleTypeRequest("BUS2", "Autobús"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void listaPorDefectoSoloActivosYAllIncluyeLasBajas() {
        crear("BUS", "Autobús");
        client.patch()
                .uri("/vehicle-types/BUS")
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.active")
                .isEqualTo(false);

        client.get()
                .uri("/vehicle-types")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(4)
                .jsonPath("$.page")
                .isEqualTo(0)
                .jsonPath("$.size")
                .isEqualTo(50);
        client.get()
                .uri("/vehicle-types?active=false")
                .exchange()
                .expectBody()
                .jsonPath("$.items[0].code")
                .isEqualTo("BUS");
        client.get()
                .uri("/vehicle-types?active=all")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(5);
        client.get()
                .uri("/vehicle-types?active=quizas")
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void editarCambiaElNombreYUnoInexistenteEs404() {
        crear("BUS", "Autobús");

        client.put()
                .uri("/vehicle-types/BUS")
                .bodyValue(new VehicleTypeUpdateRequest("Bus urbano"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Bus urbano");
        client.put()
                .uri("/vehicle-types/NADA")
                .bodyValue(new VehicleTypeUpdateRequest("x"))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void unTipoEnUsoNoSeDaDeBajaPeroUnoRetiradoNoCuenta() {
        client.post()
                .uri("/vehicles")
                .bodyValue(new VehicleRequest("ABC-123", "TRUCK", 1000))
                .exchange()
                .expectStatus()
                .isCreated();

        client.patch()
                .uri("/vehicle-types/TRUCK")
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
        client.patch()
                .uri("/vehicle-types/CAR")
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void elVehiculoSoloAceptaTiposActivosDelCatalogo() {
        client.patch()
                .uri("/vehicle-types/CAR")
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk();

        for (String type : new String[] {"CAR", "NO_EXISTE"}) {
            client.post()
                    .uri("/vehicles")
                    .bodyValue(new VehicleRequest("ABC-123", type, 1000))
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                    .expectBody()
                    .jsonPath("$.field")
                    .isEqualTo("type");
        }
    }
}
