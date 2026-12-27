package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_ALERTAS;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.alert.application.ReglasDeAlerta;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Prueba de integración de P18 por HTTP, con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class ReglaDeAlertaControllerTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReglasDeAlerta reglas;

    UUID admin;

    /**
     * La caché de reglas es de memoria: se vacía antes y después para no contaminar otras clases.
     */
    @AfterEach
    void restaurar() {
        limpiador.limpiar();
        reglas.invalidar();
    }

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

    private String token() {
        return tokens.deUsuario(admin, EnumSet.of(GESTIONAR_ALERTAS));
    }

    @Test
    void listaLosSeisTiposSembrados() {
        client.get()
                .uri("/alert-rules")
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(6)
                .jsonPath("$[?(@.type=='PICO_Y_PLACA')].enabled")
                .isEqualTo(false)
                .jsonPath("$[?(@.type=='PICO_Y_PLACA')].severity")
                .isEqualTo("MEDIUM")
                .jsonPath("$[?(@.type=='SPEEDING')].lecturasDeExceso")
                .isEqualTo(3)
                .jsonPath("$[?(@.type=='SPEEDING')].limiteGlobalKmh")
                .isEqualTo(90)
                .jsonPath("$[?(@.type=='LONG_STOP')].paradaMinimaS")
                .isEqualTo(120)
                .jsonPath("$[?(@.type=='NO_SIGNAL')].sinSenalS")
                .isEqualTo(60)
                .jsonPath("$[?(@.type=='GEOFENCE_EXIT')].severity")
                .isEqualTo("MEDIUM");
    }

    @Test
    void editaYElSiguienteGetVeElCambioConSuAutor() {
        client.put()
                .uri("/alert-rules/SPEEDING")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(
                        Map.of(
                                "enabled",
                                false,
                                "severity",
                                "HIGH",
                                "lecturasDeExceso",
                                5,
                                "limiteGlobalKmh",
                                100))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.type")
                .isEqualTo("SPEEDING")
                .jsonPath("$.enabled")
                .isEqualTo(false)
                .jsonPath("$.severity")
                .isEqualTo("HIGH")
                .jsonPath("$.lecturasDeExceso")
                .isEqualTo(5)
                .jsonPath("$.updatedBy")
                .isEqualTo(admin.toString());

        client.get()
                .uri("/alert-rules")
                .headers(c -> c.setBearerAuth(token()))
                .exchange()
                .expectBody()
                .jsonPath("$[?(@.type=='SPEEDING')].lecturasDeExceso")
                .isEqualTo(5)
                .jsonPath("$[?(@.type=='SPEEDING')].enabled")
                .isEqualTo(false);
        assertThat(
                        db.sql("SELECT updated_by FROM alert_rule_config WHERE type = 'SPEEDING'")
                                .map(fila -> fila.get("updated_by", UUID.class))
                                .one()
                                .block())
                .isEqualTo(admin);
    }

    @Test
    void valorFueraDeRangoDa422ConElCampo() {
        client.put()
                .uri("/alert-rules/SPEEDING")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(
                        Map.of(
                                "enabled",
                                true,
                                "severity",
                                "MEDIUM",
                                "lecturasDeExceso",
                                3,
                                "limiteGlobalKmh",
                                300))
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("limiteGlobalKmh");
    }

    @Test
    void severidadInvalidaDa422() {
        client.put()
                .uri("/alert-rules/GEOFENCE_EXIT")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(Map.of("enabled", true, "severity", "URGENTE"))
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("severity");
    }

    @Test
    void cuerpoSinEnabledDa422() {
        client.put()
                .uri("/alert-rules/GEOFENCE_EXIT")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(Map.of("severity", "LOW"))
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("enabled");
    }

    @Test
    void picoYPlacaNoSeEditaPorLaRutaGenerica() {
        client.put()
                .uri("/alert-rules/PICO_Y_PLACA")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(Map.of("enabled", true, "severity", "LOW"))
                .exchange()
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("type")
                .jsonPath("$.detail")
                .value(
                        String.class,
                        detalle -> assertThat(detalle).contains("/alert-rules/pico-y-placa"));
    }

    @Test
    void tipoDesconocidoDa404() {
        client.put()
                .uri("/alert-rules/OTRO")
                .headers(c -> c.setBearerAuth(token()))
                .bodyValue(Map.of("enabled", true, "severity", "LOW"))
                .exchange()
                .expectStatus()
                .isNotFound();
    }
}
