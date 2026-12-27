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
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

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
        var peticion = new VehicleRequest("ABC-123", "TRUCK", 1000);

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
        var peticion = new VehicleRequest("ABC-123", "TRUCK", 1000);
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

        var peticion = new VehicleUpdateRequest(null, "TRUCK", 2000);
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
                        .bodyValue(new VehicleRequest("ABC-123", "TRUCK", 1000))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(VehicleResponse.class)
                        .returnResult()
                        .getResponseBody();

        client.put()
                .uri("/vehicles/" + creado.id())
                .bodyValue(new VehicleUpdateRequest(null, "VAN", 1500))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.plate")
                .isEqualTo("ABC-123")
                .jsonPath("$.type")
                .isEqualTo("VAN");
    }

    @Test
    void retiradoNoVuelveAOperarDevuelve422() {
        UUID id = crear("ABC-123").id();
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
        UUID id = crear("ABC-123").id();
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
        UUID retirado = crear("PRE-001").id();
        crear("POP-001");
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
                        placas -> assertThat(placas).containsExactly("POP-001"))
                .jsonPath("$.total")
                .isEqualTo(1);
    }

    @Test
    void listadoNuncaDevuelveMasDe200() {
        // 201 filas directo por el repositorio: 201 POST harían la prueba lenta sin probar más.
        vehiculos
                .saveAll(
                        Flux.range(0, 201)
                                .map(i -> VehicleRows.nueva("PAA-" + (1000 + i), "TRUCK", 1000)))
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

    @Test
    void placaConFormatoLibreDevuelve422ConElCampoPlate() {
        client.post()
                .uri("/vehicles")
                .bodyValue(new VehicleRequest("abc 12", "TRUCK", 1000))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("plate")
                .jsonPath("$.errors[0].message")
                .value(mensaje -> assertThat((String) mensaje).contains("ABC-123"));

        assertThat(vehiculos.count().block()).isZero();
    }

    @Test
    void provinciaInexistenteYCapacidadExcesivaSeRechazan() {
        client.post()
                .uri("/vehicles")
                .bodyValue(new VehicleRequest("DBC-123", "TRUCK", 100001))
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
    }

    @Test
    void laPlacaSeGuardaEnMayusculas() {
        client.post()
                .uri("/vehicles")
                .bodyValue(new VehicleRequest("  pba-1234 ", "TRUCK", 1000))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.plate")
                .isEqualTo("PBA-1234");
    }

    @Test
    void editarPuedeCambiarLaPlaca() {
        UUID id = crear("ABC-123").id();

        client.put()
                .uri("/vehicles/{id}", id)
                .bodyValue(new VehicleUpdateRequest("gaa-4321", "VAN", 1500))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.plate")
                .isEqualTo("GAA-4321")
                .jsonPath("$.id")
                .isEqualTo(id.toString());
    }

    @Test
    void editarConLaMismaPlacaNoChoca() {
        UUID id = crear("ABC-123").id();

        client.put()
                .uri("/vehicles/{id}", id)
                .bodyValue(new VehicleUpdateRequest("ABC-123", "VAN", 1500))
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void editarConLaPlacaDeOtroVehiculoDevuelve409YNoCambiaNada() {
        UUID id = crear("ABC-123").id();
        crear("GAA-4321");

        client.put()
                .uri("/vehicles/{id}", id)
                .bodyValue(new VehicleUpdateRequest("GAA-4321", "VAN", 1500))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);

        assertThat(vehiculos.findById(id).block().plate()).isEqualTo("ABC-123");
    }

    @Test
    void editarConPlacaInvalidaDevuelve422() {
        UUID id = crear("ABC-123").id();

        client.put()
                .uri("/vehicles/{id}", id)
                .bodyValue(new VehicleUpdateRequest("ABC123", "VAN", 1500))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("plate");
    }

    @Test
    void filtraPorEstadoYPorTrozoDePlaca() {
        crear("ABC-123");
        crear("ABD-999");
        UUID enMantenimiento = crear("PQR-555").id();
        client.patch()
                .uri("/vehicles/{id}/status", enMantenimiento)
                .bodyValue(new VehicleStatusRequest(VehicleStatusDto.MAINTENANCE))
                .exchange()
                .expectStatus()
                .isOk();

        client.get()
                .uri("/vehicles?status=MAINTENANCE")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[*].plate")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        placas -> assertThat(placas).containsExactly("PQR-555"))
                .jsonPath("$.total")
                .isEqualTo(1);

        client.get()
                .uri("/vehicles?q=ab")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[*].plate")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        placas -> assertThat(placas).containsExactly("ABC-123", "ABD-999"))
                .jsonPath("$.total")
                .isEqualTo(2);

        client.get()
                .uri("/vehicles?q=ab&status=IDLE&size=1&page=1")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[*].plate")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        placas -> assertThat(placas).containsExactly("ABD-999"))
                .jsonPath("$.total")
                .isEqualTo(2);
    }

    @Test
    void elFiltroPorRetiradoMuestraLosRetirados() {
        UUID retirado = crear("PRE-001").id();
        crear("POP-001");
        client.post().uri("/vehicles/{id}/decommission", retirado).exchange().expectStatus().isOk();

        client.get()
                .uri("/vehicles?status=DECOMMISSIONED")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[*].plate")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        placas -> assertThat(placas).containsExactly("PRE-001"));
    }

    @Test
    void estadoDesconocidoEnElFiltroDevuelve422() {
        client.get()
                .uri("/vehicles?status=VOLANDO")
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("status");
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

    private static final String CON_EXENCION =
            """
            {"plate":"PBA-1234","type":"VAN","capacityKg":500,
             "picoPlacaExemption":{"reason":"  Salvoconducto AMT  ","validUntil":"2027-06-30"}}
            """;

    private WebTestClient.ResponseSpec enviar(HttpMethod metodo, String uri, String json) {
        return client.method(metodo)
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(json)
                .exchange();
    }

    private String crearExento() {
        VehicleResponse creado =
                enviar(HttpMethod.POST, "/vehicles", CON_EXENCION)
                        .expectStatus()
                        .isCreated()
                        .expectBody(VehicleResponse.class)
                        .returnResult()
                        .getResponseBody();
        return "/vehicles/" + Objects.requireNonNull(creado).id();
    }

    @Test
    void laExencionSaleEnElAltaYEnLaListaRecortada() {
        crearExento();

        client.get()
                .uri("/vehicles")
                .exchange()
                .expectBody()
                .jsonPath("$.items[0].picoPlacaExemption.reason")
                .isEqualTo("Salvoconducto AMT")
                .jsonPath("$.items[0].picoPlacaExemption.validUntil")
                .isEqualTo("2027-06-30");
    }

    @Test
    void sinExencionElCampoVieneNulo() {
        enviar(HttpMethod.POST, "/vehicles", "{\"plate\":\"PBA-1235\",\"type\":\"VAN\"}")
                .expectStatus()
                .isCreated()
                .expectBody(String.class)
                .value(cuerpo -> assertThat(cuerpo).contains("\"picoPlacaExemption\":null"));
    }

    @Test
    void editarSinElCampoConservaLaExencion() {
        String uri = crearExento();

        enviar(HttpMethod.PUT, uri, "{\"type\":\"VAN\",\"capacityKg\":700}")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.capacityKg")
                .isEqualTo(700)
                .jsonPath("$.picoPlacaExemption.reason")
                .isEqualTo("Salvoconducto AMT")
                .jsonPath("$.picoPlacaExemption.validUntil")
                .isEqualTo("2027-06-30");
    }

    @Test
    void editarConElCampoNuloQuitaLaExencion() {
        String uri = crearExento();

        enviar(HttpMethod.PUT, uri, "{\"type\":\"VAN\",\"picoPlacaExemption\":null}")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.picoPlacaExemption")
                .isEmpty();

        assertThat(vehiculos.findAll().blockFirst().picoPlacaExento()).isFalse();
    }

    @Test
    void editarReemplazaLaExencionSinVencimientoOYaVencida() {
        String uri = crearExento();

        enviar(
                        HttpMethod.PUT,
                        uri,
                        "{\"type\":\"VAN\",\"picoPlacaExemption\":{\"reason\":\"Bomberos\"}}")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.picoPlacaExemption.reason")
                .isEqualTo("Bomberos")
                .jsonPath("$.picoPlacaExemption.validUntil")
                .isEmpty();
        enviar(
                        HttpMethod.PUT,
                        uri,
                        "{\"type\":\"VAN\",\"picoPlacaExemption\":{\"reason\":\"Viejo\",\"validUntil\":\"2020-01-01\"}}")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.picoPlacaExemption.validUntil")
                .isEqualTo("2020-01-01");
    }

    @Test
    void motivoInvalidoDa422ConElCampo() {
        String uri = crearExento();
        for (String motivo : new String[] {"", "   ", "---", "a".repeat(121)}) {
            enviar(
                            HttpMethod.PUT,
                            uri,
                            "{\"type\":\"VAN\",\"picoPlacaExemption\":{\"reason\":\""
                                    + motivo
                                    + "\"}}")
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody()
                    .jsonPath("$.errors[0].field")
                    .isEqualTo("picoPlacaExemption.reason");
        }
        enviar(
                        HttpMethod.POST,
                        "/vehicles",
                        "{\"plate\":\"PBA-1236\",\"type\":\"VAN\",\"picoPlacaExemption\":{}}")
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("picoPlacaExemption.reason");
    }

    @Test
    void fechaInvalidaDa422ConElCampo() {
        String uri = crearExento();
        for (String fecha : new String[] {"2027-02-29", "mañana", "2101-01-01"}) {
            enviar(
                            HttpMethod.PUT,
                            uri,
                            "{\"type\":\"VAN\",\"picoPlacaExemption\":{\"reason\":\"X\",\"validUntil\":\""
                                    + fecha
                                    + "\"}}")
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody()
                    .jsonPath("$.field")
                    .isEqualTo("picoPlacaExemption.validUntil");
        }
    }

    @Test
    void cambiarElEstadoConservaLaExencion() {
        String uri = crearExento();

        enviar(HttpMethod.PATCH, uri + "/status", "{\"status\":\"MAINTENANCE\"}")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.picoPlacaExemption.reason")
                .isEqualTo("Salvoconducto AMT");
    }
}
