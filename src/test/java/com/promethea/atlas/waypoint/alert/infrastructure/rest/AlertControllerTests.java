package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import static com.promethea.atlas.waypoint.security.domain.Permission.RECONOCER_ALERTAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.VER_OPERACION;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Prueba de integración por HTTP, con Postgres. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class AlertControllerTests {

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;
    @Autowired AlertRepository alertas;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    VehicleRow vehiculo;
    Alert alerta;
    UUID despachador;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("CTL001", "VAN", 1000)).block();
        alerta =
                Objects.requireNonNull(
                        alertas.save(
                                        Alert.nueva(
                                                vehiculo.id(),
                                                AlertType.SPEEDING,
                                                AlertSeverity.HIGH))
                                .block());
        despachador = usuario("despachador@flota.test");
    }

    @Test
    void despachadorReconoce() {
        // Sin decidir G-WPT-023: que el cambio llegue por SSE se prueba con P11.
        client.post()
                .uri("/alerts/{id}/acknowledge", alerta.id())
                .headers(c -> c.setBearerAuth(tokenDe(despachador)))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.status")
                .isEqualTo("ACKNOWLEDGED")
                .jsonPath("$.acknowledgedBy")
                .isEqualTo(despachador.toString());

        Alert enBase = Objects.requireNonNull(alertas.findById(alerta.id()).block());
        assertThat(enBase.status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        assertThat(enBase.acknowledgedBy()).isEqualTo(despachador);
    }

    @Test
    void elPanelLlevaLaReglaDeCadaAlertaYNuloEnLasDeFabrica() {
        UUID regla = UUID.randomUUID();
        alertas.save(
                        Alert.deRegla(
                                vehiculo.id(),
                                AlertType.ZONE_ENTRY,
                                AlertSeverity.LOW,
                                regla,
                                "Puerto"))
                .block();

        client.get()
                .uri("/alerts")
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.items[?(@.type == 'ZONE_ENTRY')].ruleId")
                .isEqualTo(regla.toString())
                .jsonPath("$.items[?(@.type == 'ZONE_ENTRY')].ruleName")
                .isEqualTo("Puerto")
                .jsonPath("$.items[?(@.type == 'SPEEDING' && @.ruleId == null)].length()")
                .isNotEmpty();
        client.get()
                .uri("/vehicles/{id}/alerts", vehiculo.id())
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$[?(@.type == 'ZONE_ENTRY')].ruleName")
                .isEqualTo("Puerto");
    }

    @Test
    void supervisorRecibe403() {
        client.post()
                .uri("/alerts/{id}/acknowledge", alerta.id())
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange()
                .expectStatus()
                .isForbidden();

        Alert enBase = Objects.requireNonNull(alertas.findById(alerta.id()).block());
        assertThat(enBase.status()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(enBase.acknowledgedBy()).isNull();
    }

    @Test
    void reconocerDosVecesDa409() {
        UUID otro = usuario("otro@flota.test");
        client.post()
                .uri("/alerts/{id}/acknowledge", alerta.id())
                .headers(c -> c.setBearerAuth(tokenDe(despachador)))
                .exchange()
                .expectStatus()
                .isOk();

        client.post()
                .uri("/alerts/{id}/acknowledge", alerta.id())
                .headers(c -> c.setBearerAuth(tokenDe(otro)))
                .exchange()
                .expectStatus()
                .isEqualTo(409);

        Alert enBase = Objects.requireNonNull(alertas.findById(alerta.id()).block());
        assertThat(enBase.acknowledgedBy()).isEqualTo(despachador);
    }

    @Test
    void alertaInexistenteDa404() {
        client.post()
                .uri("/alerts/{id}/acknowledge", UUID.randomUUID())
                .headers(c -> c.setBearerAuth(tokenDe(despachador)))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void panelDevuelveSoloAbiertas() {
        Alert otra =
                Objects.requireNonNull(
                        alertas.save(
                                        Alert.nueva(
                                                vehiculo.id(),
                                                AlertType.LONG_STOP,
                                                AlertSeverity.LOW))
                                .block());
        alertas.save(otra.resuelta(OffsetDateTime.now(ZoneOffset.UTC))).block();

        client.get()
                .uri("/alerts")
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.items.length()")
                .isEqualTo(1);

        client.get()
                .uri("/alerts?size=500")
                .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.size")
                .isEqualTo(200);
    }

    private String tokenDe(UUID usuario) {
        return tokens.deUsuario(usuario, EnumSet.of(RECONOCER_ALERTAS));
    }

    /** Quien reconoce tiene que existir en {@code app_user}: lo exige fk_alert_acknowledged_by. */
    private UUID usuario(String email) {
        return Objects.requireNonNull(
                db.sql(
                                "INSERT INTO app_user (email, full_name, password_hash, role)"
                                        + " VALUES ('"
                                        + email
                                        + "', 'Operador', 'x', 'DESPACHADOR') RETURNING id")
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    @Test
    void elPanelYElHistorialLlevanElMotivo() {
        alertas.save(
                        alerta.conMotivo(
                                MotivoDeAlerta.en(new PuntoGeo(-0.18, -78.48))
                                        .conMedida(112.5, 80d)
                                        .conZona("Centro")))
                .block();

        for (String[] ruta :
                new String[][] {
                    {"/alerts", "$.items[0]"},
                    {"/vehicles/" + vehiculo.id() + "/alerts", "$[0]"}
                }) {
            client.get()
                    .uri(ruta[0])
                    .headers(c -> c.setBearerAuth(tokens.con(EnumSet.of(VER_OPERACION))))
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath(ruta[1] + ".measuredValue")
                    .isEqualTo(112.5)
                    .jsonPath(ruta[1] + ".thresholdValue")
                    .isEqualTo(80.0)
                    .jsonPath(ruta[1] + ".zoneName")
                    .isEqualTo("Centro")
                    .jsonPath(ruta[1] + ".lat")
                    .isEqualTo(-0.18)
                    .jsonPath(ruta[1] + ".lon")
                    .isEqualTo(-78.48);
        }
    }
}
