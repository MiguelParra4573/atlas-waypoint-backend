package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_ALERTAS;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.alert.application.ConfiguracionDePicoYPlaca;
import com.promethea.atlas.waypoint.alert.application.ReglasDeAlerta;
import java.time.Duration;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Prueba de integración de {@code /alert-rules/pico-y-placa} por HTTP, con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class PicoYPlacaControllerTests {

    private static final String RUTA = "/alert-rules/pico-y-placa";

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReglasDeAlerta reglas;
    @Autowired ConfiguracionDePicoYPlaca configuracion;

    UUID admin;
    UUID zona;

    @BeforeEach
    void preparar() {
        restaurar();
        admin =
                uuid(
                        "INSERT INTO app_user (email, full_name, password_hash, role) VALUES"
                                + " ('admin@flota.test', 'Admin', 'x', 'ADMIN') RETURNING id");
        zona = geocerca("Perímetro", true);
    }

    /** Las cachés son de memoria: se vacían para no contaminar otras clases. */
    @AfterEach
    void restaurar() {
        limpiador.limpiar();
        reglas.invalidar();
        configuracion.invalidar();
    }

    private UUID uuid(String sql) {
        return Objects.requireNonNull(
                db.sql(sql).map(fila -> fila.get("id", UUID.class)).one().block());
    }

    private UUID geocerca(String nombre, boolean activa) {
        return uuid(
                "INSERT INTO geofence (name, polygon, active) VALUES ('"
                        + nombre
                        + "', '[]', "
                        + activa
                        + ") RETURNING id");
    }

    private String token() {
        return tokens.deUsuario(admin, EnumSet.of(GESTIONAR_ALERTAS));
    }

    private Map<String, Object> cuerpo() {
        var cuerpo = new HashMap<String, Object>();
        cuerpo.put("enabled", true);
        cuerpo.put("severity", "HIGH");
        cuerpo.put("geofenceId", zona.toString());
        cuerpo.put("timeRanges", List.of(franja("07:00", "09:00"), franja("05:00", "06:00")));
        cuerpo.put("digitsByDay", Map.of("SATURDAY", List.of(2, 1), "MONDAY", List.of(3)));
        cuerpo.put("excludedVehicleTypes", List.of("TRUCK", "MOTORCYCLE"));
        return cuerpo;
    }

    private static Map<String, String> franja(String inicio, String fin) {
        return Map.of("start", inicio, "end", fin);
    }

    private WebTestClient.ResponseSpec guardar(Map<String, Object> cuerpo) {
        return client.put()
                .uri(RUTA)
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo)
                .exchange();
    }

    private WebTestClient.ResponseSpec ver() {
        return client.get().uri(RUTA).headers(c -> c.setBearerAuth(token())).exchange();
    }

    private void rechaza(String campo, Object valor, String campoDelError) {
        var cuerpo = cuerpo();
        cuerpo.put(campo, valor);
        guardar(cuerpo)
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo(campoDelError);
    }

    @Test
    void naceApagadaSinZonaConLosValoresSembrados() {
        ver().expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.enabled")
                .isEqualTo(false)
                .jsonPath("$.severity")
                .isEqualTo("MEDIUM")
                .jsonPath("$.geofenceId")
                .isEmpty()
                .jsonPath("$.timeRanges[0].start")
                .isEqualTo("06:00")
                .jsonPath("$.timeRanges[0].end")
                .isEqualTo("09:30")
                .jsonPath("$.timeRanges[1].start")
                .isEqualTo("16:00")
                .jsonPath("$.timeRanges[1].end")
                .isEqualTo("20:00")
                .jsonPath("$.digitsByDay.MONDAY")
                .isEqualTo(List.of(1, 2))
                .jsonPath("$.digitsByDay.FRIDAY")
                .isEqualTo(List.of(0, 9))
                .jsonPath("$.digitsByDay.SATURDAY")
                .doesNotExist()
                .jsonPath("$.excludedVehicleTypes")
                .isEmpty();
    }

    @Test
    void guardaTodoOrdenadoConSuAutor() {
        guardar(cuerpo()).expectStatus().isOk();

        ver().expectBody()
                .jsonPath("$.enabled")
                .isEqualTo(true)
                .jsonPath("$.severity")
                .isEqualTo("HIGH")
                .jsonPath("$.geofenceId")
                .isEqualTo(zona.toString())
                .jsonPath("$.timeRanges.length()")
                .isEqualTo(2)
                .jsonPath("$.timeRanges[0].start")
                .isEqualTo("05:00")
                .jsonPath("$.digitsByDay.SATURDAY")
                .isEqualTo(List.of(1, 2))
                .jsonPath("$.digitsByDay.TUESDAY")
                .doesNotExist()
                .jsonPath("$.excludedVehicleTypes")
                .isEqualTo(List.of("MOTORCYCLE", "TRUCK"))
                .jsonPath("$.updatedBy")
                .isEqualTo(admin.toString())
                .jsonPath("$.updatedAt")
                .isNotEmpty();
        client.get()
                .uri("/alert-rules")
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectBody()
                .jsonPath("$[?(@.type=='PICO_Y_PLACA')].enabled")
                .isEqualTo(true)
                .jsonPath("$[?(@.type=='PICO_Y_PLACA')].severity")
                .isEqualTo("HIGH");
    }

    @Test
    void activarSinZonaDa422YNoGuardaNada() {
        rechaza("geofenceId", null, "geofenceId");

        ver().expectBody()
                .jsonPath("$.severity")
                .isEqualTo("MEDIUM")
                .jsonPath("$.timeRanges[0].start")
                .isEqualTo("06:00");
    }

    @Test
    void apagadaSePuedeGuardarSinZona() {
        var cuerpo = cuerpo();
        cuerpo.put("enabled", false);
        cuerpo.put("geofenceId", null);

        guardar(cuerpo).expectStatus().isOk().expectBody().jsonPath("$.geofenceId").isEmpty();
    }

    @Test
    void zonaInexistenteInactivaOMalEscritaDa422() {
        rechaza("geofenceId", UUID.randomUUID().toString(), "geofenceId");
        rechaza("geofenceId", geocerca("Vieja", false).toString(), "geofenceId");
        rechaza("geofenceId", "centro", "geofenceId");
    }

    @Test
    void franjasInvalidasDan422() {
        rechaza("timeRanges", List.of(), "timeRanges");
        rechaza("timeRanges", List.of(franja("09:00", "09:00")), "timeRanges");
        rechaza("timeRanges", List.of(franja("10:00", "09:00")), "timeRanges");
        rechaza(
                "timeRanges",
                List.of(franja("06:00", "09:00"), franja("08:00", "10:00")),
                "timeRanges");
        rechaza("timeRanges", List.of(franja("6:00", "09:00")), "timeRanges");
        rechaza("timeRanges", List.of(franja("06:00", "24:00")), "timeRanges");
        rechaza(
                "timeRanges",
                IntStream.range(1, 8)
                        .mapToObj(h -> franja("0" + h + ":00", "0" + h + ":30"))
                        .toList(),
                "timeRanges");
    }

    @Test
    void digitosTiposYSeveridadInvalidosDan422() {
        rechaza("digitsByDay", Map.of("MONDAY", List.of(10)), "digitsByDay");
        rechaza("digitsByDay", Map.of("MONDAY", List.of(-1)), "digitsByDay");
        rechaza("digitsByDay", Map.of("MONDAY", List.of(1, 1)), "digitsByDay");
        rechaza("digitsByDay", Map.of("LUNES", List.of(1)), "digitsByDay");
        rechaza("excludedVehicleTypes", List.of("COHETE"), "excludedVehicleTypes");
        rechaza("severity", "URGENTE", "severity");
    }

    @Test
    void cuerpoIncompletoDa422() {
        var cuerpo = cuerpo();
        cuerpo.remove("timeRanges");

        guardar(cuerpo)
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("timeRanges");
    }

    @Test
    void elGuardadoQuedaEnAuditoria() {
        guardar(cuerpo()).expectStatus().isOk();

        String fila =
                db.sql(
                                "SELECT concat_ws('|', action, entity_type) AS f FROM audit_log"
                                        + " ORDER BY 1")
                        .map(f -> f.get("f", String.class))
                        .first()
                        // El filtro registra después de responder.
                        .repeatWhenEmpty(
                                intentos -> intentos.delayElements(Duration.ofMillis(100)).take(50))
                        .block(Duration.ofSeconds(10));
        assertThat(fila).isEqualTo("EDITAR|alert-rules");
    }
}
