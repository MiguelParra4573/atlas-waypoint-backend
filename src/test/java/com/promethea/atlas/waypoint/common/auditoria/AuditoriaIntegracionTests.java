package com.promethea.atlas.waypoint.common.auditoria;

import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_FLOTA;
import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_USUARIOS;
import static com.promethea.atlas.waypoint.security.domain.Permission.RECONOCER_ALERTAS;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** P21: la auditoría transversal y el autor de las columnas created_by/updated_by. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class AuditoriaIntegracionTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    UUID admin;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        admin =
                Objects.requireNonNull(
                        db.sql(
                                        "INSERT INTO app_user (email, full_name, password_hash,"
                                                + " role) VALUES ('admin@flota.test', 'Admin', 'x',"
                                                + " 'ADMIN') RETURNING id")
                                .map(fila -> fila.get("id", UUID.class))
                                .one()
                                .block());
    }

    @AfterEach
    void limpiar() {
        limpiador.limpiar();
    }

    private String token() {
        return tokens.deUsuario(admin, EnumSet.of(GESTIONAR_FLOTA, GESTIONAR_USUARIOS));
    }

    private UUID crearVehiculo(String placa) {
        String id =
                client.post()
                        .uri("/vehicles")
                        .headers(c -> c.setBearerAuth(token()))
                        .bodyValue(Map.of("plate", placa, "type", "TRUCK", "capacityKg", 1000))
                        .exchange()
                        .expectStatus()
                        .isCreated()
                        .expectBody(Map.class)
                        .returnResult()
                        .getResponseBody()
                        .get("id")
                        .toString();
        return UUID.fromString(id);
    }

    private long filas(String where) {
        return Objects.requireNonNull(
                db.sql("SELECT count(*) AS n FROM audit_log WHERE " + where)
                        .map(fila -> fila.get("n", Long.class))
                        .one()
                        .block());
    }

    /** La escritura ocurre después de responder, así que se espera a que aparezca. */
    private void esperarFilas(String where, long esperadas) {
        long limite = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (filas(where) != esperadas && System.nanoTime() < limite) {
            Thread.onSpinWait();
        }
        assertThat(filas(where)).isEqualTo(esperadas);
    }

    @Test
    void crearUnVehiculoDejaUnaFilaConElActor() {
        UUID id = crearVehiculo("ABC-123");

        esperarFilas("action = 'CREAR' AND entity_type = 'vehicles'", 1);
        var fila =
                db.sql(
                                "SELECT actor_id, actor_email, status, http_method FROM audit_log"
                                        + " WHERE entity_type = 'vehicles'")
                        .fetch()
                        .one()
                        .block();
        assertThat(fila)
                .containsEntry("actor_id", admin)
                .containsEntry("actor_email", "admin@flota.test")
                .containsEntry("http_method", "POST");
        assertThat(((Number) Objects.requireNonNull(fila).get("status")).intValue()).isEqualTo(201);
        assertThat(id).isNotNull();
    }

    @Test
    void editarRestablecerYCerrarSesionesQuedanRegistradosSinDatosPersonales() {
        UUID ana =
                Objects.requireNonNull(
                        db.sql(
                                        "INSERT INTO app_user (email, full_name, password_hash,"
                                                + " role) VALUES ('ana@flota.test', 'Ana', 'x',"
                                                + " 'SUPERVISOR') RETURNING id")
                                .map(fila -> fila.get("id", UUID.class))
                                .one()
                                .block());

        client.put()
                .uri("/users/{id}", ana)
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(
                        Map.of(
                                "email", "ana@flota.test",
                                "fullName", "Ana",
                                "role", "SUPERVISOR",
                                "phone", "0991234567",
                                "document", "1710034065"))
                .exchange()
                .expectStatus()
                .isOk();
        client.post()
                .uri("/users/{id}/reset-password", ana)
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isOk();
        client.delete()
                .uri("/users/{id}/sessions", ana)
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isNoContent();

        String deAna = "entity_type = 'users' AND entity_id = '" + ana + "' AND action = ";
        esperarFilas(deAna + "'EDITAR'", 1);
        esperarFilas(deAna + "'RESTABLECER_CONTRASENA'", 1);
        esperarFilas(deAna + "'CERRAR_SESION'", 1);
        assertThat(filas("detail IS NOT NULL OR path LIKE '%1710034065%'")).isZero();
    }

    @Test
    void editarCambiandoElRolSeRegistraComoCambioDeRolYEnUnaSolaFila() {
        UUID ana =
                Objects.requireNonNull(
                        db.sql(
                                        "INSERT INTO app_user (email, full_name, password_hash,"
                                                + " role) VALUES ('ana@flota.test', 'Ana', 'x',"
                                                + " 'SUPERVISOR') RETURNING id")
                                .map(fila -> fila.get("id", UUID.class))
                                .one()
                                .block());

        editar(ana, "SUPERVISOR");
        editar(ana, "DESPACHADOR");

        String deAna = "entity_type = 'users' AND entity_id = '" + ana + "'";
        esperarFilas(deAna, 2);
        esperarFilas(deAna + " AND action = 'EDITAR'", 1);
        esperarFilas(deAna + " AND action = 'CAMBIAR_ROL'", 1);
    }

    private void editar(UUID id, String rol) {
        client.put()
                .uri("/users/{id}", id)
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(Map.of("email", "ana@flota.test", "fullName", "Ana", "role", rol))
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void createdByQuedaConElUsuarioAutenticado() {
        UUID id = crearVehiculo("ABC-124");

        UUID creador =
                db.sql("SELECT created_by FROM vehicle WHERE id = :id")
                        .bind("id", id)
                        .map(fila -> fila.get("created_by", UUID.class))
                        .one()
                        .block();
        assertThat(creador).isEqualTo(admin);
    }

    @Test
    void reconocerAlertasQuedaRegistradoConElActor() {
        client.post()
                .uri("/alerts/acknowledge")
                .headers(
                        c ->
                                c.setBearerAuth(
                                        tokens.deUsuario(admin, EnumSet.of(RECONOCER_ALERTAS))))
                .bodyValue(Map.of("ids", List.of(UUID.randomUUID())))
                .exchange()
                .expectStatus()
                .isOk();

        esperarFilas(
                "action = 'RECONOCER' AND entity_type = 'alerts' AND actor_email ="
                        + " 'admin@flota.test'",
                1);
    }

    @Test
    void unaPeticionRechazadaNoDejaFila() throws InterruptedException {
        client.post()
                .uri("/vehicles")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(Map.of("plate", "", "type", "TRUCK"))
                .exchange()
                .expectStatus()
                .is4xxClientError();
        Thread.sleep(500);

        assertThat(filas("true")).isZero();
    }

    @Test
    void autenticacionNoSeAudita() throws InterruptedException {
        client.post()
                .uri("/auth/login")
                .bodyValue(Map.of("email", "admin@flota.test", "password", "mala"))
                .exchange()
                .expectStatus()
                .is4xxClientError();
        Thread.sleep(500);

        assertThat(filas("true")).isZero();
    }

    @Test
    void consultaPaginadaYFiltradaLaMasRecientePrimero() {
        crearVehiculo("ABC-125");
        crearVehiculo("ABC-126");
        esperarFilas("entity_type = 'vehicles'", 2);

        client.get()
                .uri("/audit?entityType=vehicles&size=1")
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items.length()")
                .isEqualTo(1)
                .jsonPath("$.total")
                .isEqualTo(2)
                .jsonPath("$.size")
                .isEqualTo(1)
                .jsonPath("$.items[0].action")
                .isEqualTo("CREAR")
                .jsonPath("$.items[0].actorEmail")
                .isEqualTo("admin@flota.test");
    }

    @Test
    void filtraPorAccionTextoYRangoSolosYCombinados() {
        sembrar("ana@flota.test", "CREAR", "roles", "DESPACHO", "2026-12-01T23:59:59-05:00");
        sembrar("ana@flota.test", "EDITAR", "vehicles", null, "2026-12-02T00:00:00-05:00");
        sembrar("luis@flota.test", "EDITAR", "roles", "BODEGA_1", "2026-12-02T12:00:00-05:00");
        sembrar("luis@flota.test", "BAJA", "vehicles", null, "2026-12-03T00:00:00-05:00");
        String dia = "desde=2026-12-02T00:00:00-05:00&hasta=2026-12-03T00:00:00-05:00";

        assertThat(acciones("action=editar")).containsExactly("EDITAR", "EDITAR");
        assertThat(acciones("q=ANA@")).containsExactly("EDITAR", "CREAR");
        assertThat(acciones("q=despacho")).containsExactly("CREAR");
        assertThat(acciones("q=_1")).containsExactly("EDITAR");
        assertThat(acciones("q=%")).isEmpty();
        assertThat(acciones(dia)).containsExactly("EDITAR", "EDITAR");
        assertThat(acciones(dia + "&action=EDITAR&q=luis&entityType=roles"))
                .containsExactly("EDITAR");
        assertThat(acciones("action=all&q=")).hasSize(4);
    }

    /** La ruta lleva identificadores de sesión: el texto no la mira. */
    @Test
    void elTextoNoBuscaEnLaRutaNiEnOtrosDatosDelDetalle() {
        db.sql(
                        "INSERT INTO audit_log (action, entity_type, http_method, path, status,"
                                + " detail) VALUES ('CERRAR_SESION', 'users', 'DELETE',"
                                + " '/users/x/sessions/secreto', 204, '{\"otro\":\"secreto\"}')")
                .then()
                .block();

        assertThat(acciones("q=secreto")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
        "action=borrar todo, action",
        "actorId=abc, actorId",
        "entityId=abc, entityId",
        "desde=ayer, desde",
        "'desde=2026-12-03T00:00:00Z&hasta=2026-12-02T00:00:00Z', hasta"
    })
    void unFiltroNoValidoDevuelve422ConElCampo(String consulta, String campo) {
        client.get()
                .uri("/audit?" + consulta)
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo(campo);
    }

    private List<String> acciones(String consulta) {
        List<String> acciones = new ArrayList<>();
        client.get()
                .uri("/audit?" + consulta)
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[*].action")
                .value(new ParameterizedTypeReference<List<String>>() {}, acciones::addAll);
        return acciones;
    }

    private void sembrar(
            String correo, String accion, String entidad, @Nullable String ref, String momento) {
        db.sql(
                        "INSERT INTO audit_log (actor_email, action, entity_type, http_method,"
                                + " path, status, at, detail) VALUES ('"
                                + correo
                                + "', '"
                                + accion
                                + "', '"
                                + entidad
                                + "', 'PUT', '/"
                                + entidad
                                + "', 200, '"
                                + momento
                                + "', "
                                + (ref == null ? "NULL" : "'{\"ref\":\"" + ref + "\"}'")
                                + ")")
                .then()
                .block();
    }
}
