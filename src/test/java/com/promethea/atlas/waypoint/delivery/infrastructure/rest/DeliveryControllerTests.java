package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.DeliveryRepository;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.LocationRepository;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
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

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DeliveryControllerTests {

    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-12T08:00:00Z");

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DeliveryRepository entregas;
    @Autowired LocationRepository puntos;
    @Autowired VehicleRepository vehiculos;

    private UUID origen;
    private UUID destino;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        origen = punto("Bodega norte");
        destino = punto("Cliente sur");
    }

    @Test
    void altaDevuelve201PendienteYSinVehiculo() {
        var resultado =
                alta(cuerpo(origen, INICIO.plusHours(2)))
                        .expectStatus()
                        .isCreated()
                        .expectBody(DeliveryResponse.class)
                        .returnResult();

        DeliveryResponse entrega = Objects.requireNonNull(resultado.getResponseBody());

        assertThat(entrega.status()).isEqualTo("PENDING");
        assertThat(entrega.vehicleId()).isNull();
        assertThat(entrega.cargoKg()).isEqualTo(300);
        assertThat(resultado.getResponseHeaders().getLocation())
                .hasToString("/deliveries/" + entrega.id());
    }

    @Test
    void ventanaInvertidaDevuelve422() {
        alta(cuerpo(origen, INICIO.minusHours(1)))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("plannedEnd");

        assertThat(entregas.count().block()).isZero();
    }

    @Test
    void origenInexistenteDevuelve422() {
        alta(cuerpo(UUID.randomUUID(), INICIO.plusHours(2)))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("originLocationId");
    }

    @Test
    void sinCargaDevuelve422() {
        alta(Map.of(
                        "originLocationId",
                        origen,
                        "destinationLocationId",
                        destino,
                        "plannedStart",
                        INICIO.toString(),
                        "plannedEnd",
                        INICIO.plusHours(2).toString()))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).containsExactly("cargoKg"));
    }

    @Test
    void asignarDevuelve200YSaleDeLaBandeja() {
        UUID entrega = entregaGuardada();
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.IDLE);
        verificaPendientes(1);

        asignar(entrega, vehiculo)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.vehicleId")
                .isEqualTo(vehiculo.toString())
                .jsonPath("$.status")
                .isEqualTo("PENDING");

        verificaPendientes(0);
    }

    @Test
    void reasignarCambiaElVehiculo() {
        UUID entrega = entregaGuardada();
        UUID segundo = vehiculo("ENT002", VehicleStatus.IDLE);

        asignar(entrega, vehiculo("ENT001", VehicleStatus.IDLE)).expectStatus().isOk();
        asignar(entrega, segundo).expectStatus().isOk();

        assertThat(vehiculoDe(entrega)).isEqualTo(segundo);
    }

    @Test
    void asignarVehiculoEnMantenimientoDevuelve409() {
        UUID entrega = entregaGuardada();

        asignar(entrega, vehiculo("ENT001", VehicleStatus.MAINTENANCE))
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectHeader()
                .contentType(MediaType.APPLICATION_PROBLEM_JSON);

        assertThat(vehiculoDe(entrega)).isNull();
    }

    @Test
    void reasignarEntregaEnTransitoDevuelve409() {
        UUID original = vehiculo("ENT001", VehicleStatus.ACTIVE);
        UUID entrega =
                Objects.requireNonNull(
                        entregas.save(nueva(INICIO).asignadaA(original).enTransito(INICIO))
                                .block()
                                .id());

        asignar(entrega, vehiculo("ENT002", VehicleStatus.IDLE))
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        assertThat(vehiculoDe(entrega)).isEqualTo(original);
    }

    @Test
    void asignarVehiculoInexistenteDevuelve404() {
        asignar(entregaGuardada(), UUID.randomUUID()).expectStatus().isNotFound();
    }

    @Test
    void asignarEntregaInexistenteDevuelve404() {
        asignar(UUID.randomUUID(), vehiculo("ENT001", VehicleStatus.IDLE))
                .expectStatus()
                .isNotFound();
    }

    @Test
    void bandejaNuncaDevuelveMasDe200() {
        // De la más nueva a la más antigua: si la consulta no ordenara, la primera sería otra.
        entregas.saveAll(Flux.range(0, 201).map(i -> nueva(INICIO.minusMinutes(i)))).blockLast();

        var pagina =
                client.get()
                        .uri("/deliveries/pending?size=500")
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(DeliveryPageResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(pagina).isNotNull();
        assertThat(pagina.size()).isEqualTo(200);
        assertThat(pagina.items()).hasSize(200);
        assertThat(pagina.total()).isEqualTo(201);
        assertThat(pagina.items().getFirst().plannedStart())
                .isAtSameInstantAs(INICIO.minusMinutes(200));
    }

    @Test
    void entregasDelVehiculoTraenLasAbiertasAparte() {
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.IDLE);
        entregas.save(nueva(INICIO).asignadaA(vehiculo)).block();
        Delivery antigua = entregas.save(nueva(INICIO.minusHours(3)).asignadaA(vehiculo)).block();
        entregas.save(nueva(INICIO.minusHours(6)).asignadaA(vehiculo).entregada(INICIO)).block();

        client.get()
                .uri("/vehicles/{id}/deliveries", vehiculo)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(3)
                .jsonPath("$.active.length()")
                .isEqualTo(2)
                .jsonPath("$.active[0].id")
                .isEqualTo(Objects.requireNonNull(antigua.id()).toString());
    }

    private WebTestClient.ResponseSpec alta(Map<String, Object> cuerpo) {
        return client.post().uri("/deliveries").bodyValue(cuerpo).exchange();
    }

    private WebTestClient.ResponseSpec asignar(UUID entrega, UUID vehiculo) {
        return client.put()
                .uri("/deliveries/{id}/vehicle", entrega)
                .bodyValue(Map.of("vehicleId", vehiculo))
                .exchange();
    }

    /*
    ESQUELETO · confirmarDentroDelRadioDevuelve200   (P13, criterio 5)
    Prepara   Una entrega asignada y guardada IN_TRANSIT con entregas.save(...enTransito(...)), y
              una posición del vehículo dentro del radio del destino:
              db.sql("INSERT INTO position (vehicle_id, ts, ingested_at, lat, lon)
              VALUES (...)"), con ingested_at igual a ts. Necesitas @Autowired DatabaseClient db y
              @Autowired TokensDePrueba tokens.
    Ejecuta   POST /deliveries/{id}/confirm con un token de DESPACHADOR:
              .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(Permission.CONFIRMAR_ENTREGAS))))
    Comprueba 200, status DELIVERED y actualArrivalAt no nulo.
    Terminaste Pasa. Al terminar, borra este comentario.
    */
    @Test
    void confirmarDentroDelRadioDevuelve200() {}

    /*
    ESQUELETO · confirmarFueraDelRadioDevuelve409   (P13, criterio 4)
    Prepara   Lo mismo, con la posición a varios kilómetros del destino.
    Comprueba 409, y en la base la entrega sigue IN_TRANSIT y sin actual_arrival_at.
    */
    @Test
    void confirmarFueraDelRadioDevuelve409() {}

    /*
    ESQUELETO · supervisorNoConfirma   (P13, criterio 5)
    Ejecuta   El mismo POST con un token que solo tiene VER_OPERACION.
    Comprueba 403.
    */
    @Test
    void supervisorNoConfirma() {}

    private void verificaPendientes(int esperadas) {
        client.get()
                .uri("/deliveries/pending")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(esperadas)
                .jsonPath("$.total")
                .isEqualTo(esperadas);
    }

    private Map<String, Object> cuerpo(UUID desde, OffsetDateTime fin) {
        return Map.of(
                "originLocationId",
                desde,
                "destinationLocationId",
                destino,
                "plannedStart",
                INICIO.toString(),
                "plannedEnd",
                fin.toString(),
                "cargoKg",
                300);
    }

    private Delivery nueva(OffsetDateTime inicio) {
        return Delivery.nueva(origen, destino, inicio, inicio.plusHours(2));
    }

    private UUID entregaGuardada() {
        return Objects.requireNonNull(entregas.save(nueva(INICIO)).block().id());
    }

    private UUID vehiculoDe(UUID entrega) {
        return entregas.findById(entrega).block().vehicleId();
    }

    private UUID punto(String nombre) {
        Location punto =
                Location.nueva(
                        nombre, new BigDecimal("4.750000"), new BigDecimal("-74.050000"), 100);
        return Objects.requireNonNull(puntos.save(punto).block().id());
    }

    private UUID vehiculo(String placa, VehicleStatus estado) {
        VehicleRow fila = VehicleRows.conEstado(VehicleRows.nueva(placa, "VAN", 1000), estado);
        return Objects.requireNonNull(vehiculos.save(fila).block().id());
    }
}
