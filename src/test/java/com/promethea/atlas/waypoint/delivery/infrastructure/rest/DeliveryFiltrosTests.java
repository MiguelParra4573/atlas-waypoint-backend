package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Filtros de {@code GET /deliveries}: cada uno solo, combinados, fechas y paginación. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DeliveryFiltrosTests {

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    private UUID bodega;
    private UUID farmacia;
    private UUID taller;
    private UUID centro;
    private UUID camion;

    /** Terminan justo a las 00:00 de Quito del 2 de diciembre: no tocan ese día. */
    private UUID vispera;

    private UUID manana;
    private UUID cruzaMedianoche;

    /** Empieza justo a las 00:00 de Quito del 3 de diciembre: ya es el día siguiente. */
    private UUID siguiente;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        bodega = punto("Bodega Quitumbe", "-0.29000");
        farmacia = punto("Farmacia Iñaquito", "-0.17000");
        taller = punto("Taller 100% eléctrico", "-0.10000");
        centro =
                insertar(
                        "INSERT INTO distribution_center (name, lat, lon) VALUES"
                                + " ('Bodega Quitumbe', -0.29000, -78.5) RETURNING id");
        camion =
                insertar(
                        "INSERT INTO vehicle (plate, type) VALUES ('PBC-1234', 'TRUCK') RETURNING"
                                + " id");
        vispera =
                entrega(
                        bodega,
                        farmacia,
                        null,
                        "PENDING",
                        "2026-12-01T22:00:00-05:00",
                        "2026-12-02T00:00:00-05:00");
        manana =
                entrega(
                        bodega,
                        farmacia,
                        camion,
                        "IN_TRANSIT",
                        "2026-12-02T08:00:00-05:00",
                        "2026-12-02T10:00:00-05:00");
        cruzaMedianoche =
                entrega(
                        farmacia,
                        taller,
                        camion,
                        "DELAYED",
                        "2026-12-02T23:00:00-05:00",
                        "2026-12-03T01:00:00-05:00");
        siguiente =
                entrega(
                        farmacia,
                        taller,
                        null,
                        "PENDING",
                        "2026-12-03T00:00:00-05:00",
                        "2026-12-03T02:00:00-05:00");
    }

    @Test
    void sinParametrosDevuelveTodasLaMasRecientePrimero() {
        DeliveryPageResponse pagina = listar("");

        assertThat(ids(pagina)).containsExactly(siguiente, cruzaMedianoche, manana, vispera);
        assertThat(pagina.total()).isEqualTo(4);
        assertThat(pagina.size()).isEqualTo(50);
        assertThat(ids(listar("status=all&unassigned=all&q="))).isEqualTo(ids(pagina));
    }

    @Test
    void cadaFiltroPorSeparado() {
        assertThat(ids(listar("status=PENDING"))).containsExactly(siguiente, vispera);
        assertThat(ids(listar("vehicleId=" + camion))).containsExactly(cruzaMedianoche, manana);
        assertThat(ids(listar("originLocationId=" + bodega))).containsExactly(manana, vispera);
        assertThat(ids(listar("originCenterId=" + centro))).containsExactly(manana, vispera);
        assertThat(ids(listar("destinationLocationId=" + taller)))
                .containsExactly(siguiente, cruzaMedianoche);
        assertThat(ids(listar("unassigned=true"))).containsExactly(siguiente, vispera);
        assertThat(ids(listar("unassigned=false"))).containsExactly(cruzaMedianoche, manana);
    }

    @Test
    void elOrdenAscendenteSirveParaLaBandejaDeSinAsignar() {
        assertThat(ids(listar("unassigned=true&order=asc"))).containsExactly(vispera, siguiente);
    }

    @Test
    void unDiaDeQuitoTraeLasVentanasQueSeSolapan() {
        String dia = "desde=2026-12-02T00:00:00-05:00&hasta=2026-12-03T00:00:00-05:00";

        DeliveryPageResponse pagina = listar(dia);

        assertThat(ids(pagina)).containsExactly(cruzaMedianoche, manana);
        assertThat(pagina.total()).isEqualTo(2);
        assertThat(ids(listar("desde=2026-12-02T00:00:00-05:00")))
                .containsExactly(siguiente, cruzaMedianoche, manana);
        assertThat(ids(listar("hasta=2026-12-02T00:00:00-05:00"))).containsExactly(vispera);
    }

    @Test
    void elTextoBuscaEnOrigenDestinoYPlaca() {
        assertThat(ids(listar("q=quitumbe"))).containsExactly(manana, vispera);
        assertThat(ids(listar("q=electrico"))).containsExactly(siguiente, cruzaMedianoche);
        assertThat(ids(listar("q=pbc1234"))).containsExactly(cruzaMedianoche, manana);
        assertThat(ids(listar("q=PBC-12"))).containsExactly(cruzaMedianoche, manana);
        assertThat(ids(listar("q=nada"))).isEmpty();
    }

    @Test
    void losComodinesSonTextoCorriente() {
        assertThat(ids(listar("q=100%"))).containsExactly(siguiente, cruzaMedianoche);
        assertThat(ids(listar("q=_"))).isEmpty();
        assertThat(ids(listar("q=-"))).isEmpty();
    }

    @Test
    void losFiltrosSeCombinan() {
        DeliveryPageResponse pagina =
                listar(
                        "status=DELAYED&vehicleId="
                                + camion
                                + "&originLocationId="
                                + farmacia
                                + "&destinationLocationId="
                                + taller
                                + "&unassigned=false&q=pbc&desde=2026-12-02T00:00:00-05:00"
                                + "&hasta=2026-12-03T00:00:00-05:00");

        assertThat(ids(pagina)).containsExactly(cruzaMedianoche);
        assertThat(pagina.total()).isEqualTo(1);
        assertThat(listar("vehicleId=" + camion + "&unassigned=true").total()).isZero();
    }

    @Test
    void laPaginacionNoRepiteNiPierdeConHorasIguales() {
        for (int i = 0; i < 5; i++) {
            entrega(
                    bodega,
                    taller,
                    null,
                    "PENDING",
                    "2026-12-10T08:00:00-05:00",
                    "2026-12-10T09:00:00-05:00");
        }
        List<UUID> vistas = new ArrayList<>();
        for (int pagina = 0; pagina < 4; pagina++) {
            DeliveryPageResponse respuesta = listar("status=PENDING&size=2&page=" + pagina);
            assertThat(respuesta.total()).isEqualTo(7);
            vistas.addAll(ids(respuesta));
        }

        assertThat(vistas).hasSize(7).doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @CsvSource({
        "status=VOLANDO, status",
        "vehicleId=abc, vehicleId",
        "originLocationId=abc, originLocationId",
        "originCenterId=abc, originCenterId",
        "destinationLocationId=abc, destinationLocationId",
        "unassigned=quizas, unassigned",
        "desde=2026-12-01, desde",
        "hasta=manana, hasta",
        "order=placa, order",
        "q=a\u0000b, q"
    })
    void unValorNoValidoDevuelve422ConElCampo(String consulta, String campo) {
        rechaza(consulta, campo);
    }

    @Test
    void rangoInvertidoDevuelve422() {
        rechaza("desde=2026-12-03T00:00:00-05:00&hasta=2026-12-02T00:00:00-05:00", "hasta");
    }

    @Test
    void losVehiculosAsignablesSonLosOperativosSegunLaMismaReglaQueAsignar() {
        insertar(
                "INSERT INTO vehicle (plate, type, status, capacity_kg) VALUES ('GAA-0001',"
                        + " 'VAN', 'MAINTENANCE', 500) RETURNING id");
        String nombreVan = nombreDeTipo("VAN");
        String nombreCamion = nombreDeTipo("TRUCK");
        // Un tipo dado de baja sigue nombrando a los vehículos que lo tienen.
        db.sql("UPDATE vehicle_type SET active = false WHERE code = 'VAN'").then().block();
        insertar(
                "INSERT INTO vehicle (plate, type, status) VALUES ('ZAA-0002', 'VAN',"
                        + " 'DECOMMISSIONED') RETURNING id");

        List<AssignableVehicleResponse> vehiculos =
                client.get()
                        .uri("/deliveries/assignable-vehicles")
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBodyList(AssignableVehicleResponse.class)
                        .returnResult()
                        .getResponseBody();

        assertThat(vehiculos)
                .extracting(
                        AssignableVehicleResponse::plate,
                        AssignableVehicleResponse::typeName,
                        AssignableVehicleResponse::status,
                        AssignableVehicleResponse::capacityKg,
                        AssignableVehicleResponse::acceptsDeliveries)
                .containsExactly(
                        tuple("GAA-0001", nombreVan, "MAINTENANCE", 500, false),
                        tuple("PBC-1234", nombreCamion, "IDLE", null, true));
    }

    private String nombreDeTipo(String codigo) {
        return Objects.requireNonNull(
                db.sql("SELECT name FROM vehicle_type WHERE code = '" + codigo + "'")
                        .map(fila -> fila.get("name", String.class))
                        .one()
                        .block());
    }

    private void rechaza(String consulta, String campo) {
        client.get()
                .uri("/deliveries?" + consulta)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo(campo);
    }

    private DeliveryPageResponse listar(String consulta) {
        return Objects.requireNonNull(
                client.get()
                        .uri("/deliveries?" + consulta)
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectBody(DeliveryPageResponse.class)
                        .returnResult()
                        .getResponseBody());
    }

    private static List<UUID> ids(DeliveryPageResponse pagina) {
        return pagina.items().stream().map(DeliveryResponse::id).toList();
    }

    private UUID punto(String nombre, String lat) {
        return insertar(
                "INSERT INTO location (name, lat, lon, radius_m) VALUES ('"
                        + nombre
                        + "', "
                        + lat
                        + ", -78.5, 100) RETURNING id");
    }

    private UUID entrega(
            UUID origen,
            UUID destino,
            @org.jspecify.annotations.Nullable UUID vehiculo,
            String estado,
            String inicio,
            String fin) {
        return insertar(
                "INSERT INTO delivery (origin_location_id, destination_location_id, vehicle_id,"
                        + " status, planned_start, planned_end) VALUES ('"
                        + origen
                        + "', '"
                        + destino
                        + "', "
                        + (vehiculo == null ? "NULL" : "'" + vehiculo + "'")
                        + ", '"
                        + estado
                        + "', '"
                        + inicio
                        + "', '"
                        + fin
                        + "') RETURNING id");
    }

    private UUID insertar(String sql) {
        return Objects.requireNonNull(
                db.sql(sql).map(fila -> fila.get("id", UUID.class)).one().block());
    }
}
