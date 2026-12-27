package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import static com.promethea.atlas.waypoint.security.domain.Permission.RECONOCER_ALERTAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.VER_OPERACION;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** {@code GET /alerts/inbox} por HTTP, con Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class BandejaDeAlertasTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-20T10:00:00Z");

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
    }

    @Test
    void cadaVehiculoLlevaSusAlertasYSusContadores() {
        UUID vehiculo = vehiculo("PBA-0091");
        UUID vieja = alerta(vehiculo, "SPEEDING", "LOW", "ACTIVE", 0);
        UUID grave = alerta(vehiculo, "LONG_STOP", "HIGH", "ACKNOWLEDGED", 1);
        UUID media = alerta(vehiculo, "NO_SIGNAL", "MEDIUM", "ACTIVE", 2);
        UUID bajaReciente = alerta(vehiculo, "GEOFENCE_EXIT", "LOW", "ACTIVE", 3);
        alerta(vehiculo, "PICO_Y_PLACA", "HIGH", "RESOLVED", 4);

        client.get()
                .uri("/alerts/inbox")
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.items[0].vehicleId")
                .isEqualTo(vehiculo.toString())
                .jsonPath("$.items[0].plate")
                .isEqualTo("PBA-0091")
                .jsonPath("$.items[0].vehicleStatus")
                .isEqualTo("IDLE")
                .jsonPath("$.items[0].driverName")
                .isEmpty()
                .jsonPath("$.items[0].maxSeverity")
                .isEqualTo("HIGH")
                .jsonPath("$.items[0].openCount")
                .isEqualTo(4)
                .jsonPath("$.items[0].unacknowledgedCount")
                .isEqualTo(3)
                .jsonPath("$.items[0].lastTriggeredAt")
                .value(
                        String.class,
                        momento ->
                                assertThat(OffsetDateTime.parse(momento))
                                        .isAtSameInstantAs(BASE.plusMinutes(3)))
                .jsonPath("$.items[0].alerts[0].id")
                .isEqualTo(grave.toString())
                .jsonPath("$.items[0].alerts[1].id")
                .isEqualTo(media.toString())
                .jsonPath("$.items[0].alerts[2].id")
                .isEqualTo(bajaReciente.toString())
                .jsonPath("$.items[0].alerts[3].id")
                .isEqualTo(vieja.toString())
                .jsonPath("$.items[0].alerts[0].type")
                .isEqualTo("LONG_STOP")
                .jsonPath("$.page")
                .isEqualTo(0)
                .jsonPath("$.size")
                .isEqualTo(50)
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.openAlerts")
                .isEqualTo(4)
                .jsonPath("$.unacknowledgedAlerts")
                .isEqualTo(3);
    }

    @Test
    void elConductorEsElAsignadoAhora() {
        UUID vehiculo = vehiculo("PBA-0091");
        alerta(vehiculo, "SPEEDING", "LOW", "ACTIVE", 0);
        asignar(conductor("Ana Anterior"), vehiculo, BASE.minusDays(2), BASE.minusDays(1));
        asignar(conductor("Luis Actual"), vehiculo, BASE.minusDays(1), null);

        assertThat(consultar("").items())
                .extracting(VehiculoEnBandejaResponse::driverName)
                .containsExactly("Luis Actual");
    }

    @Test
    void ordenaPorGravedadMaximaLuegoPorDisparoYLuegoPorId() {
        UUID bajaReciente = vehiculo("PBA-0001");
        alerta(bajaReciente, "SPEEDING", "LOW", "ACTIVE", 50);
        UUID media = vehiculo("PBA-0002");
        alerta(media, "SPEEDING", "MEDIUM", "ACTIVE", 40);
        UUID altaVieja = vehiculo("PBA-0003");
        alerta(altaVieja, "SPEEDING", "HIGH", "ACTIVE", 1);
        UUID altaReciente = vehiculo("PBA-0004");
        // Su gravedad es la alta, aunque la última en dispararse sea una baja.
        alerta(altaReciente, "SPEEDING", "HIGH", "ACTIVE", 2);
        alerta(altaReciente, "NO_SIGNAL", "LOW", "ACTIVE", 30);
        UUID empateUno = vehiculo("PBA-0005");
        alerta(empateUno, "SPEEDING", "LOW", "ACTIVE", 10);
        UUID empateDos = vehiculo("PBA-0006");
        alerta(empateDos, "SPEEDING", "LOW", "ACTIVE", 10);
        List<UUID> empatados =
                Stream.of(empateUno, empateDos)
                        .sorted(Comparator.comparing(UUID::toString))
                        .toList();

        assertThat(consultar("").items())
                .extracting(VehiculoEnBandejaResponse::vehicleId)
                .containsExactly(
                        altaReciente,
                        altaVieja,
                        media,
                        bajaReciente,
                        empatados.get(0),
                        empatados.get(1));
    }

    @Test
    void losFiltrosSeAplicanALasAlertasYSusContadores() {
        UUID uno = vehiculo("PBA-0091");
        alerta(uno, "SPEEDING", "HIGH", "ACTIVE", 0);
        alerta(uno, "NO_SIGNAL", "LOW", "ACKNOWLEDGED", 1);
        UUID dos = vehiculo("GSK-1234");
        alerta(dos, "SPEEDING", "LOW", "ACKNOWLEDGED", 2);

        BandejaResponse porTipo = consultar("type=NO_SIGNAL");
        assertThat(porTipo.items())
                .singleElement()
                .satisfies(
                        v -> {
                            assertThat(v.vehicleId()).isEqualTo(uno);
                            assertThat(v.maxSeverity()).isEqualTo("LOW");
                            assertThat(v.openCount()).isEqualTo(1);
                            assertThat(v.unacknowledgedCount()).isZero();
                            assertThat(v.alerts())
                                    .extracting(AlertResponse::type)
                                    .containsExactly("NO_SIGNAL");
                        });
        assertThat(porTipo.openAlerts()).isEqualTo(1);
        assertThat(porTipo.unacknowledgedAlerts()).isZero();

        assertThat(consultar("severity=LOW").items())
                .extracting(VehiculoEnBandejaResponse::vehicleId)
                .containsExactly(dos, uno);
        assertThat(consultar("status=ACTIVE").items())
                .extracting(VehiculoEnBandejaResponse::vehicleId)
                .containsExactly(uno);

        BandejaResponse reconocidas = consultar("status=ACKNOWLEDGED");
        assertThat(reconocidas.total()).isEqualTo(2);
        assertThat(reconocidas.openAlerts()).isEqualTo(2);
        assertThat(reconocidas.unacknowledgedAlerts()).isZero();

        assertThat(consultar("type=SPEEDING&severity=LOW&status=ACKNOWLEDGED&q=gsk").items())
                .extracting(VehiculoEnBandejaResponse::vehicleId)
                .containsExactly(dos);
        BandejaResponse sinCoincidencias = consultar("type=SPEEDING&severity=HIGH&q=GSK");
        assertThat(sinCoincidencias.items()).isEmpty();
        assertThat(sinCoincidencias.total()).isZero();
        assertThat(sinCoincidencias.openAlerts()).isZero();
        // Un parámetro vacío es como si no viniera.
        assertThat(consultar("type=&severity=&status=&q=").total()).isEqualTo(2);
    }

    @Test
    void qEsUnTrozoDePlacaSinMayusculasYSinComodines() {
        UUID uno = vehiculo("PBA-0091");
        alerta(uno, "SPEEDING", "HIGH", "ACTIVE", 0);
        UUID raro = vehiculo("A_B%1");
        alerta(raro, "SPEEDING", "LOW", "ACTIVE", 0);

        assertThat(consultarPlaca("ba-00"))
                .extracting(VehiculoEnBandejaResponse::vehicleId)
                .containsExactly(uno);
        assertThat(consultarPlaca("%"))
                .extracting(VehiculoEnBandejaResponse::vehicleId)
                .containsExactly(raro);
        assertThat(consultarPlaca("_"))
                .extracting(VehiculoEnBandejaResponse::vehicleId)
                .containsExactly(raro);
        assertThat(consultarPlaca("P_A")).isEmpty();
        assertThat(consultarPlaca("P%1")).isEmpty();
        assertThat(consultarPlaca("\\\\")).isEmpty();
    }

    @Test
    void paginaPorVehiculoConLosTotalesDeTodaLaConsulta() {
        // Cinco vehículos empatados: el orden lo decide el id y no puede repetir ni saltar.
        List<UUID> creados =
                Stream.of("PBA-0001", "PBA-0002", "PBA-0003", "PBA-0004", "PBA-0005")
                        .map(this::vehiculo)
                        .sorted(Comparator.comparing(UUID::toString))
                        .toList();
        for (UUID vehiculo : creados) {
            alerta(vehiculo, "SPEEDING", "HIGH", "ACTIVE", 0);
            alerta(vehiculo, "NO_SIGNAL", "LOW", "ACKNOWLEDGED", 0);
        }

        List<UUID> recorridos =
                Stream.of(0, 1, 2)
                        .flatMap(
                                pagina -> {
                                    BandejaResponse respuesta = consultar("size=2&page=" + pagina);
                                    assertThat(respuesta.total()).isEqualTo(5);
                                    assertThat(respuesta.openAlerts()).isEqualTo(10);
                                    assertThat(respuesta.unacknowledgedAlerts()).isEqualTo(5);
                                    assertThat(respuesta.items())
                                            .allSatisfy(v -> assertThat(v.alerts()).hasSize(2));
                                    return respuesta.items().stream();
                                })
                        .map(VehiculoEnBandejaResponse::vehicleId)
                        .toList();
        assertThat(recorridos).containsExactlyElementsOf(creados);

        BandejaResponse masAlla = consultar("size=2&page=9");
        assertThat(masAlla.items()).isEmpty();
        assertThat(masAlla.page()).isEqualTo(9);
        assertThat(masAlla.total()).isEqualTo(5);
        assertThat(masAlla.openAlerts()).isEqualTo(10);
        assertThat(consultar("size=500").size()).isEqualTo(200);
    }

    @Test
    void noSalenLosVehiculosDadosDeBajaNiLosQueSoloTienenResueltas() {
        UUID deBaja = vehiculo("PBA-0001");
        alerta(deBaja, "SPEEDING", "HIGH", "ACTIVE", 0);
        db.sql("UPDATE vehicle SET status = 'DECOMMISSIONED' WHERE id = :id")
                .bind("id", deBaja)
                .fetch()
                .rowsUpdated()
                .block();
        UUID cerrado = vehiculo("PBA-0002");
        alerta(cerrado, "SPEEDING", "HIGH", "RESOLVED", 0);

        BandejaResponse respuesta = consultar("");
        assertThat(respuesta.items()).isEmpty();
        assertThat(respuesta.total()).isZero();
        assertThat(respuesta.openAlerts()).isZero();
        assertThat(respuesta.unacknowledgedAlerts()).isZero();
    }

    @Test
    void unFiltroInvalidoDa422ConElCampo() {
        for (String[] caso :
                new String[][] {
                    {"type=VELOCIDAD", "type", "El filtro de tipo no es válido."},
                    {"severity=ALTA", "severity", "El filtro de gravedad no es válido."},
                    {"status=RESOLVED", "status", "El filtro de estado no es válido."},
                    {"status=active", "status", "El filtro de estado no es válido."}
                }) {
            client.get()
                    .uri("/alerts/inbox?" + caso[0])
                    .exchange()
                    .expectStatus()
                    .isEqualTo(422)
                    .expectBody()
                    .jsonPath("$.field")
                    .isEqualTo(caso[1])
                    .jsonPath("$.detail")
                    .isEqualTo(caso[2]);
        }
        client.get().uri("/alerts/inbox?page=uno").exchange().expectStatus().isBadRequest();
    }

    @Test
    void exigeSesionYElPermisoDeVerLaOperacion() {
        client.mutate()
                .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                .build()
                .get()
                .uri("/alerts/inbox")
                .exchange()
                .expectStatus()
                .isUnauthorized();
        client.get()
                .uri("/alerts/inbox")
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(RECONOCER_ALERTAS))))
                .exchange()
                .expectStatus()
                .isForbidden();
    }

    private BandejaResponse consultar(String parametros) {
        return Objects.requireNonNull(
                client.get()
                        .uri("/alerts/inbox?" + parametros)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(BandejaResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private List<VehiculoEnBandejaResponse> consultarPlaca(String q) {
        return Objects.requireNonNull(
                        client.get()
                                .uri("/alerts/inbox?q={q}", q)
                                .exchange()
                                .expectStatus()
                                .isOk()
                                .expectBody(BandejaResponse.class)
                                .returnResult()
                                .getResponseBody())
                .items();
    }

    private UUID vehiculo(String placa) {
        return Objects.requireNonNull(
                vehiculos.save(VehicleRows.nueva(placa, "VAN", 1000)).block().id());
    }

    private UUID alerta(
            UUID vehiculo, String tipo, String gravedad, String estado, int minutoDeDisparo) {
        return Objects.requireNonNull(
                db.sql(
                                "INSERT INTO alert (vehicle_id, type, severity, status,"
                                        + " triggered_at) VALUES (:v, :tipo, :gravedad, :estado,"
                                        + " :momento) RETURNING id")
                        .bind("v", vehiculo)
                        .bind("tipo", tipo)
                        .bind("gravedad", gravedad)
                        .bind("estado", estado)
                        .bind("momento", BASE.plusMinutes(minutoDeDisparo))
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    private UUID conductor(String nombre) {
        return Objects.requireNonNull(
                db.sql("INSERT INTO driver (full_name) VALUES (:n) RETURNING id")
                        .bind("n", nombre)
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    private void asignar(
            UUID conductor, UUID vehiculo, OffsetDateTime desde, OffsetDateTime hasta) {
        var sql =
                db.sql(
                                "INSERT INTO driver_assignment (driver_id, vehicle_id, started_at,"
                                        + " ended_at) VALUES (:c, :v, :desde, :hasta)")
                        .bind("c", conductor)
                        .bind("v", vehiculo)
                        .bind("desde", desde);
        sql =
                hasta == null
                        ? sql.bindNull("hasta", OffsetDateTime.class)
                        : sql.bind("hasta", hasta);
        sql.fetch().rowsUpdated().block();
    }
}
