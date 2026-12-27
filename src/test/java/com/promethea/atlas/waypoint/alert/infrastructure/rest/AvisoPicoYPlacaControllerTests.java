package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import static com.promethea.atlas.waypoint.security.domain.Permission.VER_OPERACION;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.alert.application.CalendarioDeFeriados;
import com.promethea.atlas.waypoint.alert.application.ConfiguracionDePicoYPlaca;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Prueba de integración de {@code GET /fleet/pico-y-placa}, con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class AvisoPicoYPlacaControllerTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ConfiguracionDePicoYPlaca configuracion;
    @Autowired CalendarioDeFeriados feriados;

    @BeforeEach
    void preparar() {
        restaurar();
    }

    @AfterEach
    void restaurar() {
        limpiador.limpiar();
        configuracion.invalidar();
        feriados.invalidar();
    }

    private void sql(String sentencia) {
        db.sql(sentencia).fetch().rowsUpdated().block();
    }

    private void encender() {
        sql("INSERT INTO geofence (name, polygon) VALUES ('Perímetro', '[]')");
        sql(
                "UPDATE alert_rule_config SET enabled = true, geofence_id = (SELECT id FROM"
                        + " geofence) WHERE type = 'PICO_Y_PLACA'");
        configuracion.invalidar();
    }

    private WebTestClient.ResponseSpec aviso(String consulta) {
        return client.get()
                .uri("/fleet/pico-y-placa" + consulta)
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange();
    }

    @Test
    void listaPorPlacaSoloLosOperativosSinExencion() {
        encender();
        sql(
                "INSERT INTO vehicle (plate, type, status) VALUES ('PBB0002', 'VAN', 'IDLE'),"
                        + " ('PBA0001', 'CAR', 'MAINTENANCE'), ('PBC0001', 'VAN',"
                        + " 'DECOMMISSIONED'), ('PBD0003', 'VAN', 'IDLE')");
        sql(
                "INSERT INTO vehicle (plate, type, pico_placa_exento, pico_placa_motivo) VALUES"
                        + " ('PBE0001', 'VAN', true, 'Salud')");

        aviso("?date=2026-12-14")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.date")
                .isEqualTo("2026-12-14")
                .jsonPath("$.enabled")
                .isEqualTo(true)
                .jsonPath("$.applies")
                .isEqualTo(true)
                .jsonPath("$.reason")
                .isEmpty()
                .jsonPath("$.holidayName")
                .isEmpty()
                .jsonPath("$.digits")
                .isEqualTo(List.of(1, 2))
                .jsonPath("$.timeRanges[0].start")
                .isEqualTo("06:00")
                .jsonPath("$.vehicles.length()")
                .isEqualTo(2)
                .jsonPath("$.vehicles[0].plate")
                .isEqualTo("PBA0001")
                .jsonPath("$.vehicles[1].plate")
                .isEqualTo("PBB0002")
                .jsonPath("$.vehicles[0].id")
                .isNotEmpty();
    }

    @Test
    void enFeriadoNoAplicaYLoDice() {
        encender();
        sql("INSERT INTO vehicle (plate, type) VALUES ('PBA0001', 'VAN')");

        aviso("?date=2027-01-01")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.applies")
                .isEqualTo(false)
                .jsonPath("$.reason")
                .isEqualTo("HOLIDAY")
                .jsonPath("$.holidayName")
                .isEqualTo("Año Nuevo")
                .jsonPath("$.vehicles")
                .isEmpty();
    }

    @Test
    void deFabricaEstaApagada() {
        aviso("")
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.applies")
                .isEqualTo(false)
                .jsonPath("$.reason")
                .isEqualTo("DISABLED")
                .jsonPath("$.date")
                .isNotEmpty();
    }

    @Test
    void fechaInvalidaDa422() {
        aviso("?date=2027-13-01")
                .expectStatus()
                .isEqualTo(422)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("date");
    }
}
