package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.DeliveryRepository;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.LocationRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.math.BigDecimal;
import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

/*
CLASE       VehicleControllerTests (prueba de integración de la API, Postgres real)
PARA QUÉ    Demuestra el "Hecho cuando" de la Fase 1 para la ficha P01: los endpoints CRUD pasan sus
            pruebas contra un Postgres real en Testcontainers.
SE USA EN   ./mvnw verify, con Podman o Docker encendido.

PREPARACIÓN
  1. Anotar con @Import(TestcontainersConfiguration.class), @SpringBootTest y
     @AutoConfigureWebTestClient, como las pruebas de repositorio que ya existen.
  2. Inyectar WebTestClient, DatabaseCleaner y DeliveryRepository con @Autowired en campos: en
     las pruebas está permitido.
  3. Limpiar la base en un @BeforeEach con limpiador.limpiar().

PRUEBAS A ESCRIBIR, EN ORDEN
  1. altaDevuelve201ConLocationYQuedaIdle: POST con placa nueva; 201, cabecera Location con el id,
     y el cuerpo trae status IDLE sin haberlo pedido.
  2. altaConPlacaRepetidaDevuelve422SinSegundaFila: dos POST con la misma placa; el segundo da 422
     con application/problem+json, y en la base queda una sola fila.
  3. altaConDatosInvalidosDevuelve422ConLosCampos: plate vacío y capacityKg negativo; 422 y la
     propiedad errors nombra los dos campos.
  4. editarUnVehiculoInexistenteDevuelve404.
  5. editarConservaLaPlaca: PUT con otro tipo; 200 y la misma placa.
  6. retiradoNoVuelveAOperarDevuelve422.
  7. retirarConEntregaEnTransitoDevuelve409YNoCambiaElEstado: insertar una entrega IN_TRANSIT del
     vehículo con DeliveryRepository; el POST de retiro da 409 y un GET posterior lo muestra en su
     estado anterior.
  8. retiradoNoApareceEnElListado: el GET del listado no lo trae y el total no lo cuenta.
  9. listadoNuncaDevuelveMasDe200: insertar 201 vehículos y pedir size=500; llegan 200 y size
     dice 200.

LISTO CUANDO
  Las nueve pruebas pasan con ./mvnw verify y cubren los criterios de aceptación 1, 2, 4, 5 y 6
  de la ficha P01.

PARA ENTENDER
  Patrón    Prueba de punta a punta del módulo: HTTP real, base real, sin simular nada propio.
  Hilos     WebTestClient espera cada respuesta dentro de la prueba; está bien porque es src/test.
  Funciones Consumer en consumeWith(respuesta -> ...) para revisar el cuerpo.
  Evita     Probar la autorización por rol aquí: es de la Fase 2, cuando exista el módulo security.
*/
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class VehicleControllerTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired VehicleRepository vehiculos;
    @Autowired DeliveryRepository entregas;
    @Autowired LocationRepository ubicaciones;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void altaDevuelve201ConLocationYQuedaIdle() {
        // Preparar: el Json
        var peticion = new VehicleRequest("ABC123", "TRUCK", 1000);

        // Actuar: el "send" de Postman
        var resultado =
                client.post()
                        .uri("/vehicles")
                        .bodyValue(peticion)
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(VehicleResponse.class)
                        .returnResult();

        VehicleResponse cuerpo = resultado.getResponseBody();
        URI location = resultado.getResponseHeaders().getLocation();

        // Verificar
        assertThat(cuerpo.status()).isEqualTo(VehicleStatusDto.IDLE);
        assertThat(location).hasToString("/vehicles/" + cuerpo.id());
    }

    @Test
    void altaConPlacaRepetidaDevuelve422SinSegundaFila() {
        var peticion = new VehicleRequest("ABC123", "TRUCK", 1000);
        client.post().uri("/vehicles").bodyValue(peticion).exchange().expectStatus().isCreated();

        client.post()
                .uri("/vehicles")
                .bodyValue(peticion)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);

        assertThat(vehiculos.count().block()).isEqualTo(1);
    }

    @Test
    void altaConDatosInvalidosDevuelve422ConLosCampos() {
        var peticion = new VehicleRequest("", "TRUCK", -1000);
        client.post()
                .uri("/vehicles")
                .bodyValue(peticion)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos ->
                                assertThat(campos)
                                        .containsExactlyInAnyOrder("plate", "capacityKg"));

        assertThat(vehiculos.count().block()).isEqualTo(0);
    }

    @Test
    void editarUnVehiculoInexistenteDevuelve404() {

        var peticion = new VehicleUpdateRequest("TRUCK", 2000);
        client.put()
                .uri("/vehicles/{id}", UUID.randomUUID())
                .bodyValue(peticion)
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void editarConservaLaPlaca() {
        VehicleResponse creado =
                client.post()
                        .uri("/vehicles")
                        .bodyValue(new VehicleRequest("ABC123", "TRUCK", 1000))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(VehicleResponse.class)
                        .returnResult()
                        .getResponseBody();

        client.put()
                .uri("/vehicles/" + creado.id())
                .bodyValue(new VehicleUpdateRequest("VAN", 1500))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.plate")
                .isEqualTo("ABC123")
                .jsonPath("$.type")
                .isEqualTo("VAN");
    }

    @Test
    void retiradoNoVuelveAOperarDevuelve422() {
        UUID id = crear("ABC123").id();
        client.post().uri("/vehicles/{id}/decommission", id).exchange().expectStatus().isOk();

        client.patch()
                .uri("/vehicles/{id}/status", id)
                .bodyValue(new VehicleStatusRequest(VehicleStatusDto.IDLE))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void retirarConEntregaEnTransitoDevuelve409YNoCambiaElEstado() {
        UUID id = crear("ABC123").id();
        entregaEnTransito(id);

        client.post()
                .uri("/vehicles/{id}/decommission", id)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);

        client.get()
                .uri("/vehicles")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[0].id")
                .isEqualTo(id.toString())
                .jsonPath("$.items[0].status")
                .isEqualTo("IDLE");
    }

    @Test
    void retiradoNoApareceEnElListado() {
        UUID retirado = crear("RET001").id();
        crear("OPE001");
        client.post().uri("/vehicles/{id}/decommission", retirado).exchange().expectStatus().isOk();

        client.get()
                .uri("/vehicles")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[*].plate")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        placas -> assertThat(placas).containsExactly("OPE001"))
                .jsonPath("$.total")
                .isEqualTo(1);
    }

    @Test
    void listadoNuncaDevuelveMasDe200() {
        // 201 filas directo por el repositorio: 201 POST harían la prueba lenta sin probar más.
        vehiculos
                .saveAll(Flux.range(0, 201).map(i -> VehicleRows.nueva("P" + i, "TRUCK", 1000)))
                .then()
                .block();

        client.get()
                .uri("/vehicles?page=0&size=500")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(200)
                .jsonPath("$.size")
                .isEqualTo(200)
                .jsonPath("$.total")
                .isEqualTo(201);
    }

    private VehicleResponse crear(String placa) {
        VehicleResponse creado =
                client.post()
                        .uri("/vehicles")
                        .bodyValue(new VehicleRequest(placa, "TRUCK", 1000))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(VehicleResponse.class)
                        .returnResult()
                        .getResponseBody();
        return Objects.requireNonNull(creado);
    }

    /** Entrega asignada al vehículo y en tránsito, con origen y destino propios. */
    private void entregaEnTransito(UUID vehiculoId) {
        Location origen = ubicacion("Bodega norte", "4.750000", "-74.050000");
        Location destino = ubicacion("Cliente sur", "4.580000", "-74.120000");
        OffsetDateTime ahora = OffsetDateTime.now(ZoneOffset.UTC);
        Delivery entrega =
                entregas.save(Delivery.nueva(origen.id(), destino.id(), ahora, ahora.plusHours(2)))
                        .block();
        entrega = entregas.save(Objects.requireNonNull(entrega).asignadaA(vehiculoId)).block();
        entregas.save(Objects.requireNonNull(entrega).enTransito(ahora.plusMinutes(5))).block();
    }

    private Location ubicacion(String nombre, String latitud, String longitud) {
        Location guardada =
                ubicaciones
                        .save(
                                Location.nueva(
                                        nombre,
                                        new BigDecimal(latitud),
                                        new BigDecimal(longitud),
                                        100))
                        .block();
        return Objects.requireNonNull(guardada);
    }
}
