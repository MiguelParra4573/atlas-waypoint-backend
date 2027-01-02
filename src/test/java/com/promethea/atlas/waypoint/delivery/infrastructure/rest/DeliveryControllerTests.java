package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.DeliveryRepository;
import com.promethea.atlas.waypoint.delivery.infrastructure.persistence.LocationRepository;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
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
    @Autowired DatabaseClient db;
    @Autowired TokensDePrueba tokens;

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
    void origenIgualADestinoDevuelve422() {
        alta(cuerpo(destino, INICIO.plusHours(2)))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("destinationLocationId");
    }

    @Test
    void cargaMayorALaCapacidadAlAsignarDevuelve422EnCargoKg() {
        UUID entrega =
                Objects.requireNonNull(entregas.save(nueva(INICIO).conCarga(1500)).block().id());
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.IDLE);

        asignar(entrega, vehiculo)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("cargoKg");
        assertThat(vehiculoDe(entrega)).isNull();
    }

    @Test
    void listarFiltraPorEstadoYPagina() {
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.IDLE);
        entregas.save(nueva(INICIO)).block();
        entregas.save(nueva(INICIO.plusHours(1)).asignadaA(vehiculo).enTransito(INICIO)).block();
        entregas.save(nueva(INICIO.plusHours(2)).asignadaA(vehiculo).enTransito(INICIO)).block();

        client.get()
                .uri("/deliveries?status=IN_TRANSIT")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(2)
                .jsonPath("$.items.length()")
                .isEqualTo(2);
        client.get()
                .uri("/deliveries?size=1&page=1")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(3)
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.items[0].status")
                .isEqualTo("IN_TRANSIT");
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
    void cargaDe100001Devuelve422EnCargoKg() {
        alta(cuerpoConCarga(100_001))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(
                        new ParameterizedTypeReference<List<String>>() {},
                        campos -> assertThat(campos).containsExactly("cargoKg"));
    }

    @Test
    void cargaDe100000PasaLaValidacion() {
        alta(cuerpoConCarga(100_000))
                .expectStatus()
                .isCreated()
                .expectBody()
                .jsonPath("$.cargoKg")
                .isEqualTo(100_000);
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

    @Test
    void confirmarDentroDelRadioDevuelve200() {
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.ACTIVE);
        UUID entrega = enTransito(vehiculo);
        posicion(vehiculo, 4.750300);

        confirmar(entrega, tokens.con(EnumSet.of(Permission.CONFIRMAR_ENTREGAS)))
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("DELIVERED")
                .jsonPath("$.actualArrivalAt")
                .isNotEmpty();
    }

    @Test
    void confirmarFueraDelRadioDevuelve409() {
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.ACTIVE);
        UUID entrega = enTransito(vehiculo);
        posicion(vehiculo, 4.800000);

        confirmar(entrega, tokens.con(EnumSet.of(Permission.CONFIRMAR_ENTREGAS)))
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);

        Delivery guardada = entregas.findById(entrega).block();
        assertThat(guardada.status()).isEqualTo(DeliveryStatus.IN_TRANSIT);
        assertThat(guardada.actualArrivalAt()).isNull();
    }

    @Test
    void supervisorNoConfirma() {
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.ACTIVE);
        UUID entrega = enTransito(vehiculo);
        posicion(vehiculo, 4.750300);

        confirmar(entrega, tokens.con(EnumSet.of(Permission.VER_OPERACION)))
                .expectStatus()
                .isForbidden();
    }

    @Test
    void noEntregarFueraDelRadioCierraLiberaElVehiculoYLaAlertaYEmiteElEvento() {
        UUID vehiculo = vehiculo("ENT001", VehicleStatus.ACTIVE);
        UUID entrega = enTransito(vehiculo);
        posicion(vehiculo, 4.800000);
        db.sql(
                        """
                        INSERT INTO alert (vehicle_id, delivery_id, type, severity, status)
                        VALUES (:v, :d, 'DELIVERY_DELAYED', 'MEDIUM', 'ACTIVE')
                        """)
                .bind("v", vehiculo)
                .bind("d", entrega)
                .fetch()
                .rowsUpdated()
                .block();

        noEntregar(entrega, "WRONG_ADDRESS")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("NOT_DELIVERED")
                .jsonPath("$.failureReason")
                .isEqualTo("WRONG_ADDRESS")
                .jsonPath("$.actualArrivalAt")
                .isEmpty();

        assertThat(texto("SELECT status AS v FROM vehicle")).isEqualTo("IDLE");
        assertThat(texto("SELECT status AS v FROM alert")).isEqualTo("RESOLVED");
        assertThat(
                        texto(
                                "SELECT payload::text AS v FROM outbox WHERE aggregate_type ="
                                        + " 'DELIVERY'"))
                .contains("NOT_DELIVERED", "WRONG_ADDRESS");
        client.get()
                .uri("/deliveries?status=NOT_DELIVERED")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.items[0].failureReason")
                .isEqualTo("WRONG_ADDRESS");

        noEntregar(entrega, "WRONG_ADDRESS").expectStatus().isEqualTo(HttpStatus.CONFLICT);
        confirmar(entrega, tokens.conTodos()).expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{}",
                "{\"reason\":null}",
                "{\"reason\":\"NOT_LOADED\"}",
                "{\"reason\":\"X\"}"
            })
    void noEntregarSinUnMotivoDeclarableDevuelve422EnReason(String cuerpo) {
        UUID entrega = enTransito(vehiculo("ENT001", VehicleStatus.ACTIVE));

        client.post()
                .uri("/deliveries/{id}/fail", entrega)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("reason");

        assertThat(entregas.findById(entrega).block().status())
                .isEqualTo(DeliveryStatus.IN_TRANSIT);
    }

    @Test
    void noEntregarSinCuerpoDevuelve422EnReason() {
        client.post()
                .uri("/deliveries/{id}/fail", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("reason");
    }

    @Test
    void noEntregarUnaPendienteDevuelve409() {
        noEntregar(entregaGuardada(), "NO_TIME").expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    private WebTestClient.ResponseSpec noEntregar(UUID entrega, String motivo) {
        return client.post()
                .uri("/deliveries/{id}/fail", entrega)
                .headers(
                        c -> c.setBearerAuth(tokens.con(EnumSet.of(Permission.CONFIRMAR_ENTREGAS))))
                .bodyValue(Map.of("reason", motivo))
                .exchange();
    }

    private String texto(String sql) {
        return db.sql(sql).map(fila -> fila.get("v", String.class)).one().block();
    }

    private WebTestClient.ResponseSpec confirmar(UUID entrega, String token) {
        return client.post()
                .uri("/deliveries/{id}/confirm", entrega)
                .headers(c -> c.setBearerAuth(token))
                .exchange();
    }

    private UUID enTransito(UUID vehiculo) {
        return Objects.requireNonNull(
                entregas.save(nueva(INICIO).asignadaA(vehiculo).enTransito(INICIO)).block().id());
    }

    private void posicion(UUID vehiculo, double lat) {
        db.sql(
                        """
                        INSERT INTO position (vehicle_id, ts, ingested_at, lat, lon)
                        VALUES (:v, :ts, :ts, :lat, :lon)
                        """)
                .bind("v", vehiculo)
                .bind("ts", INICIO.plusHours(1))
                .bind("lat", lat)
                .bind("lon", -74.050000)
                .fetch()
                .rowsUpdated()
                .block();
    }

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

    private Map<String, Object> cuerpoConCarga(int cargoKg) {
        Map<String, Object> datos = new HashMap<>(cuerpo(origen, INICIO.plusHours(2)));
        datos.put("cargoKg", cargoKg);
        return datos;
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
