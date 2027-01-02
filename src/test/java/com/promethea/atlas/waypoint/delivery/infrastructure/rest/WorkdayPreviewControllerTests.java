package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.delivery.application.WorkdayStore;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * {@code POST /workdays/preview} contra Postgres real. Las reglas de cada campo están en {@code
 * RevisionDePaquetesTests}; el 401 y el 403, además, en {@code AuthorizationMatrixTests}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient(timeout = "PT60S")
class WorkdayPreviewControllerTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired WorkdayStore jornadas;

    private UUID centro;
    private UUID camion;
    private LocalDate dia;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        centro =
                uno(
                        "INSERT INTO distribution_center (name, lat, lon)"
                                + " VALUES ('Norte', -0.1, -78.48) RETURNING id");
        camion =
                uno(
                        "INSERT INTO vehicle (plate, type, capacity_kg, status)"
                                + " VALUES ('PBA-1234', 'TRUCK', 1000, 'IDLE') RETURNING id");
        // El primer día laborable desde hoy, con el horario inicial de lunes a viernes.
        dia = LocalDate.now(DeliveryWindowTemplate.ZONA);
        while (dia.getDayOfWeek().getValue() > 5) {
            dia = dia.plusDays(1);
        }
    }

    private UUID uno(String sql) {
        return db.sql(sql).mapValue(UUID.class).one().block(Duration.ofSeconds(10));
    }

    private Map<String, Object> fila(String codigo) {
        var fila = new HashMap<String, Object>();
        fila.put("date", dia.toString());
        fila.put("plate", "PBA-1234");
        fila.put("code", codigo);
        fila.put("recipient", "Ana Pérez");
        fila.put("address", "Calle sin catálogo 1");
        fila.put("cargoKg", 10);
        fila.put("lat", -0.18);
        fila.put("lon", -78.48);
        return fila;
    }

    private WebTestClient.ResponseSpec enviar(Object cuerpo) {
        return client.post()
                .uri("/workdays/preview")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange();
    }

    private WorkdayPreviewResponse revisar(List<Map<String, Object>> filas) {
        return enviar(Map.of("centerId", centro, "rows", filas))
                .expectStatus()
                .isOk()
                .expectBody(WorkdayPreviewResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private void jornada(WorkdayPackage... paquetes) {
        var ubicacion =
                Location.dePaquete(
                        "Casa", new BigDecimal("-0.180000"), new BigDecimal("-78.480000"), 100);
        OffsetDateTime salida = enQuito(9);
        jornadas.crear(
                        Workday.nueva(
                                camion,
                                dia,
                                centro,
                                Location.dePaquete(
                                        "Norte",
                                        new BigDecimal("-0.100000"),
                                        new BigDecimal("-78.480000"),
                                        100),
                                new PlannedHours(salida, enQuito(17), 5, 0),
                                null,
                                List.of(WorkdayStop.nueva(ubicacion, null, List.of(paquetes)))))
                .block(Duration.ofSeconds(10));
    }

    private OffsetDateTime enQuito(int hora) {
        return dia.atTime(hora, 0).atZone(DeliveryWindowTemplate.ZONA).toOffsetDateTime();
    }

    private WorkdayPackage paquete(String codigo, int kilos) {
        return WorkdayPackage.nuevo(codigo, 1, "Cliente", kilos, enQuito(9), enQuito(17));
    }

    /** Criterio 2 de P23, y la lectura de la jornada en borrador. */
    @Test
    void laMismaListaYaGuardadaAvisaEnCadaFilaYElBorradorSumaSuPeso() {
        jornada(paquete("A", 300), paquete("B", 400));

        WorkdayPreviewResponse respuesta = revisar(List.of(fila("A"), fila("B"), fila("C")));

        assertThat(respuesta.rows())
                .extracting(WorkdayPreviewResponse.Row::status)
                .containsExactly("ERROR", "ERROR", "OK");
        assertThat(respuesta.rows().get(0).errors().get(0).message()).contains("Ya hay un paquete");
        assertThat(respuesta.vehicles())
                .singleElement()
                .satisfies(
                        vehiculo -> {
                            assertThat(vehiculo.totalKg()).isEqualTo(730);
                            assertThat(vehiculo.excessKg()).isZero();
                            assertThat(vehiculo.existingWorkdayId()).isNotNull();
                        });
        assertThat(db.sql("SELECT count(*) FROM delivery").mapValue(Long.class).one().block())
                .isEqualTo(2);
        assertThat(db.sql("SELECT count(*) FROM audit_log").mapValue(Long.class).one().block())
                .isZero();
    }

    @Test
    void elUltimoIntentoNoEntregadoPideReprogramarYLaJornadaConfirmadaNoAdmiteMas() {
        jornada(paquete("FALLIDO", 5));
        db.sql(
                        "UPDATE delivery SET status = 'NOT_DELIVERED', failure_reason = 'REJECTED';"
                                + " UPDATE workday SET status = 'CONFIRMED'")
                .then()
                .block();

        WorkdayPreviewResponse respuesta = revisar(List.of(fila("FALLIDO")));

        assertThat(respuesta.rows().get(0).errors())
                .extracting("field")
                .containsExactly("code", "plate");
        assertThat(respuesta.rows().get(0).errors().get(0).message()).contains("reprográmalo");
    }

    /** Un número o una fecha mal escritos no impiden leer la petición. */
    @Test
    void losDatosMalEscritosVanEnSuFila() {
        var mala = fila("M");
        mala.put("date", "31/12/2026");
        mala.put("cargoKg", 12.5);
        mala.put("lat", "abc");
        mala.put("windowStart", 9);
        mala.put("windowEnd", "99:99");
        var buena = fila("B");
        buena.put("cargoKg", "12");
        var filas = new ArrayList<Map<String, Object>>(List.of(mala, buena));
        filas.add(null);

        WorkdayPreviewResponse respuesta = revisar(filas);

        assertThat(respuesta.rows())
                .extracting(WorkdayPreviewResponse.Row::index, WorkdayPreviewResponse.Row::status)
                .containsExactly(tuple(0, "ERROR"), tuple(1, "OK"), tuple(2, "ERROR"));
        assertThat(respuesta.rows().get(0).errors())
                .extracting("field")
                .containsExactly("date", "cargoKg", "windowStart", "windowEnd", "lat");
        assertThat(respuesta.rows().get(1).location().lat()).isEqualByComparingTo("-0.18");
    }

    @Test
    void sinCoordenadasNiCatalogoQuedaPorResolver() {
        var fila = fila("1");
        fila.remove("lat");
        fila.remove("lon");

        assertThat(revisar(List.of(fila)).rows())
                .extracting(WorkdayPreviewResponse.Row::status)
                .containsExactly("UNRESOLVED");
    }

    /** Con todos los textos al máximo y en caracteres de tres bytes pasa de los 256 KB. */
    private List<Map<String, Object>> filasAlMaximo(int cuantas) {
        return IntStream.range(0, cuantas)
                .mapToObj(
                        i -> {
                            var fila = fila(String.format("%060d", i).replace('0', '€'));
                            fila.put("recipient", "€".repeat(150));
                            fila.put("address", "€".repeat(197) + String.format("%03d", i));
                            fila.put("windowStart", "09:00");
                            fila.put("windowEnd", "17:00");
                            if (i % 2 == 0) {
                                fila.remove("lat");
                                fila.remove("lon");
                            }
                            return fila;
                        })
                .toList();
    }

    @Test
    void caben500FilasConSusTextosAlMaximo() {
        List<Map<String, Object>> filas = filasAlMaximo(500);
        long desde = System.nanoTime();

        WorkdayPreviewResponse respuesta = revisar(filas);

        System.out.println(
                "500 filas revisadas en " + (System.nanoTime() - desde) / 1_000_000 + " ms");
        assertThat(respuesta.rows()).hasSize(500);
        assertThat(respuesta.rows())
                .extracting(WorkdayPreviewResponse.Row::status)
                .contains("OK", "UNRESOLVED");
    }

    @Test
    void la501DaUn422() {
        enviar(Map.of("centerId", centro, "rows", filasAlMaximo(501)))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("rows");
    }

    @Test
    void unCuerpoEnormeDa413() {
        var fila = fila("1");
        fila.put("address", "x".repeat(LimiteDeListaConfig.BYTES_MAXIMOS));

        enviar(Map.of("centerId", centro, "rows", List.of(fila)))
                .expectStatus()
                .isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
    }

    @Test
    void sinCentroSinFilasOConUnCentroQueNoExisteDa422() {
        enviar(Map.of("rows", List.of()))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .value(campos -> assertThat((List<?>) campos).hasSize(2));
        enviar(Map.of("centerId", UUID.randomUUID(), "rows", List.of(fila("1"))))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("centerId");
    }

    @Test
    void elSupervisorRecibe403() {
        client.post()
                .uri("/workdays/preview")
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + tokens.con(EnumSet.of(Permission.VER_OPERACION)))
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of("centerId", centro, "rows", List.of(fila("1"))))
                .exchange()
                .expectStatus()
                .isForbidden();
    }
}
