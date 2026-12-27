package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_ALERTAS;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.alert.application.ReglasDeAlerta;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Las reglas propias de P18 por HTTP, con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class ReglaPropiaControllerTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReglasDeAlerta reglas;

    UUID admin;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        reglas.invalidar();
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
    void restaurar() {
        limpiador.limpiar();
        reglas.invalidar();
    }

    private String token() {
        return tokens.deUsuario(admin, EnumSet.of(GESTIONAR_ALERTAS));
    }

    private static Map<String, Object> velocidad(String nombre, int limite, String... vehiculos) {
        return Map.of(
                "type",
                "SPEEDING",
                "name",
                nombre,
                "enabled",
                true,
                "severity",
                "HIGH",
                "lecturasDeExceso",
                3,
                "limiteGlobalKmh",
                limite,
                "vehicleTypes",
                List.of(vehiculos));
    }

    private WebTestClient.ResponseSpec crear(Object cuerpo) {
        return client.post()
                .uri("/alert-rules/custom")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo)
                .exchange();
    }

    private UUID creada(String nombre, String... vehiculos) {
        Map<?, ?> cuerpo =
                crear(velocidad(nombre, 60, vehiculos))
                        .expectStatus()
                        .isCreated()
                        .expectBody(Map.class)
                        .returnResult()
                        .getResponseBody();
        return UUID.fromString(Objects.requireNonNull(cuerpo).get("id").toString());
    }

    private WebTestClient.ResponseSpec editar(UUID id, Object cuerpo) {
        return client.put()
                .uri("/alert-rules/custom/" + id)
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(cuerpo)
                .exchange();
    }

    private WebTestClient.ResponseSpec borrar(UUID id) {
        return client.delete()
                .uri("/alert-rules/custom/" + id)
                .headers(c -> c.setBearerAuth(token()))
                .exchange();
    }

    private WebTestClient.BodyContentSpec listar() {
        return client.get()
                .uri("/alert-rules")
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody();
    }

    private long contar(String consulta) {
        return Objects.requireNonNull(
                db.sql(consulta).map(fila -> fila.get(0, Long.class)).one().block());
    }

    private UUID idDeFabrica() {
        return Objects.requireNonNull(
                db.sql("SELECT id FROM alert_rule_config WHERE type = 'SPEEDING' AND de_fabrica")
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    @Test
    void creaConLocationYElListadoLaPoneDespuesDeLasDeFabricaPorNombre() {
        crear(velocidad("Zeta", 60, "MOTORCYCLE"))
                .expectStatus()
                .isCreated()
                .expectHeader()
                .valueMatches("Location", "/alert-rules/custom/[0-9a-f-]{36}")
                .expectBody()
                .jsonPath("$.id")
                .isNotEmpty()
                .jsonPath("$.name")
                .isEqualTo("Zeta")
                .jsonPath("$.deFabrica")
                .isEqualTo(false)
                .jsonPath("$.vehicleTypes[0]")
                .isEqualTo("MOTORCYCLE")
                .jsonPath("$.limiteGlobalKmh")
                .isEqualTo(60)
                .jsonPath("$.updatedBy")
                .isEqualTo(admin.toString());
        creada("Alfa", "CAR", "VAN");

        listar().jsonPath("$.length()")
                .isEqualTo(8)
                .jsonPath("$[0].type")
                .isEqualTo("SPEEDING")
                .jsonPath("$[0].id")
                .isEqualTo(idDeFabrica().toString())
                .jsonPath("$[0].name")
                .isEmpty()
                .jsonPath("$[0].deFabrica")
                .isEqualTo(true)
                .jsonPath("$[0].vehicleTypes.length()")
                .isEqualTo(0)
                .jsonPath("$[4].type")
                .isEqualTo("DELIVERY_DELAYED")
                .jsonPath("$[5].type")
                .isEqualTo("PICO_Y_PLACA")
                .jsonPath("$[6].name")
                .isEqualTo("Alfa")
                .jsonPath("$[6].vehicleTypes.length()")
                .isEqualTo(2)
                .jsonPath("$[7].name")
                .isEqualTo("Zeta");
    }

    @Test
    void editarLaDeFabricaNoTocaLasPropias() {
        creada("Motos", "MOTORCYCLE");

        client.put()
                .uri("/alert-rules/SPEEDING")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(
                        Map.of(
                                "enabled",
                                false,
                                "severity",
                                "LOW",
                                "lecturasDeExceso",
                                5,
                                "limiteGlobalKmh",
                                100))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.deFabrica")
                .isEqualTo(true);

        listar().jsonPath("$[6].limiteGlobalKmh")
                .isEqualTo(60)
                .jsonPath("$[6].enabled")
                .isEqualTo(true);
    }

    @Test
    void repetirCondicionYTipoDa409AunqueEsteInactivaYNoDejaNada() {
        UUID id = creada("Motos", "MOTORCYCLE");
        editar(
                        id,
                        Map.of(
                                "type",
                                "SPEEDING",
                                "name",
                                "Motos",
                                "enabled",
                                false,
                                "severity",
                                "HIGH",
                                "lecturasDeExceso",
                                3,
                                "limiteGlobalKmh",
                                60,
                                "vehicleTypes",
                                List.of("MOTORCYCLE")))
                .expectStatus()
                .isOk();

        crear(velocidad("Otra", 50, "CAR", "MOTORCYCLE"))
                .expectStatus()
                .isEqualTo(409)
                .expectBody()
                .jsonPath("$.detail")
                .value(
                        detalle ->
                                assertThat(detalle.toString())
                                        .contains(
                                                "Ya existe una regla propia de exceso de"
                                                        + " velocidad"));
        assertThat(contar("SELECT count(*) FROM alert_rule_config WHERE NOT de_fabrica"))
                .isEqualTo(1);
        assertThat(contar("SELECT count(*) FROM alert_rule_vehicle_type")).isEqualTo(1);
    }

    @Test
    void otraCondicionSiPuedeUsarElMismoTipo() {
        creada("Motos", "MOTORCYCLE");

        crear(
                        Map.of(
                                "type",
                                "NO_SIGNAL",
                                "name",
                                "Motos calladas",
                                "enabled",
                                true,
                                "severity",
                                "LOW",
                                "sinSenalS",
                                120,
                                "vehicleTypes",
                                List.of("MOTORCYCLE")))
                .expectStatus()
                .isCreated();
    }

    @Test
    void dosAltasSimultaneasDejanUnaSolaYUn409() {
        for (int vuelta = 0; vuelta < 5; vuelta++) {
            String token = token();
            var uno = CompletableFuture.supplyAsync(() -> estadoDeAlta(token, "CAR", "VAN"));
            var dos = CompletableFuture.supplyAsync(() -> estadoDeAlta(token, "VAN", "CAR"));

            assertThat(List.of(uno.join(), dos.join())).containsExactlyInAnyOrder(201, 409);
            assertThat(contar("SELECT count(*) FROM alert_rule_config WHERE NOT de_fabrica"))
                    .isEqualTo(1);
            assertThat(contar("SELECT count(*) FROM alert_rule_vehicle_type")).isEqualTo(2);
            db.sql("DELETE FROM alert_rule_config WHERE NOT de_fabrica").then().block();
        }
    }

    private int estadoDeAlta(String token, String... vehiculos) {
        return client.mutate()
                .responseTimeout(Duration.ofSeconds(20))
                .build()
                .post()
                .uri("/alert-rules/custom")
                .headers(c -> c.setBearerAuth(token))
                .bodyValue(velocidad("Livianos", 60, vehiculos))
                .exchange()
                .returnResult(byte[].class)
                .getStatus()
                .value();
    }

    @Test
    void cadaErrorDeDatosDa422ConSuCampo() {
        crear(
                        Map.of(
                                "type", "GEOFENCE_EXIT",
                                "name", "Motos",
                                "enabled", true,
                                "severity", "LOW",
                                "vehicleTypes", List.of("CAR")))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("type");
        crear(velocidad("...", 60, "CAR")).expectBody().jsonPath("$.field").isEqualTo("name");
        crear(velocidad("Motos", 300, "CAR"))
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("limiteGlobalKmh");
        crear(velocidad("Motos", 60)).expectBody().jsonPath("$.field").isEqualTo("vehicleTypes");
        crear(velocidad("Motos", 60, "NAVE"))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("vehicleTypes");
        crear(Map.of("type", "SPEEDING", "name", "Motos", "severity", "LOW"))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("enabled");
        assertThat(contar("SELECT count(*) FROM alert_rule_config WHERE NOT de_fabrica")).isZero();
    }

    @Test
    void editaLosTiposYUnConflictoDejaLaReglaComoEstaba() {
        UUID motos = creada("Motos", "MOTORCYCLE");
        creada("Autos", "CAR");

        editar(motos, velocidad("Motos y furgonetas", 50, "MOTORCYCLE", "VAN"))
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.name")
                .isEqualTo("Motos y furgonetas")
                .jsonPath("$.vehicleTypes.length()")
                .isEqualTo(2);
        editar(motos, velocidad("Todo", 40, "CAR")).expectStatus().isEqualTo(409);

        listar().jsonPath("$[7].name")
                .isEqualTo("Motos y furgonetas")
                .jsonPath("$[7].limiteGlobalKmh")
                .isEqualTo(50)
                .jsonPath("$[7].vehicleTypes[1]")
                .isEqualTo("VAN");
    }

    @Test
    void cambiarLaCondicionDa422EnType() {
        UUID id = creada("Motos", "MOTORCYCLE");

        editar(
                        id,
                        Map.of(
                                "type",
                                "LONG_STOP",
                                "name",
                                "Motos",
                                "enabled",
                                true,
                                "severity",
                                "LOW",
                                "paradaMinimaS",
                                60,
                                "vehicleTypes",
                                List.of("MOTORCYCLE")))
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("type");
    }

    @Test
    void loQueNoEsUnaReglaPropiaDa404() {
        UUID fabrica = idDeFabrica();

        editar(fabrica, velocidad("Motos", 60, "CAR")).expectStatus().isNotFound();
        editar(UUID.randomUUID(), velocidad("Motos", 60, "CAR")).expectStatus().isNotFound();
        borrar(fabrica).expectStatus().isNotFound();
        borrar(UUID.randomUUID()).expectStatus().isNotFound();
        assertThat(contar("SELECT count(*) FROM alert_rule_config")).isEqualTo(6);
    }

    @Test
    void borrarQuitaLaReglaYSusTiposYLiberaElTipo() {
        UUID id = creada("Motos", "MOTORCYCLE");

        borrar(id).expectStatus().isNoContent();

        listar().jsonPath("$.length()").isEqualTo(6);
        assertThat(contar("SELECT count(*) FROM alert_rule_vehicle_type")).isZero();
        creada("Motos otra vez", "MOTORCYCLE");
    }

    @Test
    void darDeBajaUnTipoUsadoPorUnaReglaSiguePermitidoYNoLaToca() {
        creada("Motos", "MOTORCYCLE");

        client.patch()
                .uri("/vehicle-types/MOTORCYCLE")
                .bodyValue(Map.of("active", false))
                .exchange()
                .expectStatus()
                .isOk();

        listar().jsonPath("$[6].vehicleTypes[0]").isEqualTo("MOTORCYCLE");
    }

    @Test
    void crearEditarYBorrarQuedanEnLaAuditoria() {
        UUID id = creada("Motos", "MOTORCYCLE");
        editar(id, velocidad("Motos", 50, "MOTORCYCLE")).expectStatus().isOk();
        borrar(id).expectStatus().isNoContent();

        esperar("action = 'CREAR' AND entity_id IS NULL AND detail->>'ref' = 'custom'");
        esperar("action = 'EDITAR' AND entity_id = '" + id + "'");
        esperar("action = 'BAJA' AND entity_id = '" + id + "'");
        assertThat(
                        contar(
                                "SELECT count(*) FROM audit_log WHERE entity_type = 'alert-rules'"
                                        + " AND actor_id = '"
                                        + admin
                                        + "'"))
                .isEqualTo(3);
    }

    /** La escritura ocurre después de responder, así que se espera a que aparezca. */
    private void esperar(String donde) {
        String consulta = "SELECT count(*) FROM audit_log WHERE " + donde;
        long limite = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (contar(consulta) != 1 && System.nanoTime() < limite) {
            Thread.onSpinWait();
        }
        assertThat(contar(consulta)).isEqualTo(1);
    }
}
