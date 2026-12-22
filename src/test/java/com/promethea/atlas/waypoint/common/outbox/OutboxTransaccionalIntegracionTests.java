package com.promethea.atlas.waypoint.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import reactor.core.publisher.Mono;

/**
 * T01 contra Postgres real: guardar una alerta deja la fila de {@code outbox} en la misma
 * transacción, y si el {@code INSERT} del outbox falla, la alerta tampoco queda. El relé está
 * apagado en las pruebas (no hay Kafka), así que las filas quedan pendientes.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class OutboxTransaccionalIntegracionTests {

    @Autowired AlertService servicio;

    @Autowired DatabaseClient db;

    @Autowired DatabaseCleaner limpiador;

    @Autowired VehicleRepository vehiculos;

    @MockitoSpyBean OutboxStore outbox;

    private UUID vehicleId;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehicleId =
                Objects.requireNonNull(
                        Objects.requireNonNull(
                                        vehiculos
                                                .save(VehicleRows.nueva("OUT001", "TRUCK", 5000))
                                                .block())
                                .id());
    }

    private long contar(String tabla) {
        return Objects.requireNonNull(
                db.sql("SELECT count(*) AS n FROM " + tabla)
                        .map(fila -> fila.get("n", Long.class))
                        .one()
                        .block());
    }

    /** Quien reconoce tiene que existir en app_user: lo exige fk_alert_acknowledged_by. */
    private UUID usuario() {
        return Objects.requireNonNull(
                db.sql(
                                "INSERT INTO app_user (email, full_name, password_hash, role)"
                                    + " VALUES ('op@flota.test', 'Operador', 'x', 'DESPACHADOR')"
                                    + " RETURNING id")
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }

    @Test
    void alertaGuardadaDejaUnaFilaDeOutboxPendiente() {
        Alert guardada =
                servicio.crear(Alert.nueva(vehicleId, AlertType.SPEEDING, AlertSeverity.HIGH))
                        .block();

        assertThat(contar("alert")).isEqualTo(1);
        var fila =
                db.sql(
                                "SELECT aggregate_type, aggregate_id, event_type, message_key,"
                                        + " published_at FROM outbox")
                        .fetch()
                        .one()
                        .block();
        assertThat(fila)
                .containsEntry("aggregate_type", "ALERT")
                .containsEntry("aggregate_id", Objects.requireNonNull(guardada).id())
                .containsEntry("event_type", "ALERT_CREATED")
                .containsEntry("message_key", vehicleId.toString())
                .containsEntry("published_at", null);
    }

    @Test
    void reconocerYResolverAgreganCadaUnoSuFila() {
        UUID id =
                Objects.requireNonNull(
                        Objects.requireNonNull(
                                        servicio.crear(
                                                        Alert.nueva(
                                                                vehicleId,
                                                                AlertType.SPEEDING,
                                                                AlertSeverity.HIGH))
                                                .block())
                                .id());

        servicio.reconocer(id, usuario()).block();
        servicio.resolver(id).block();

        var tipos =
                db.sql("SELECT event_type FROM outbox ORDER BY created_at, id")
                        .map(fila -> fila.get("event_type", String.class))
                        .all()
                        .collectList()
                        .block();
        assertThat(tipos).containsExactly("ALERT_CREATED", "ALERT_ACKNOWLEDGED", "ALERT_RESOLVED");
    }

    @Test
    void siFallaElInsertDelOutboxLaAlertaTampocoQueda() {
        doReturn(Mono.error(new IllegalStateException("insert outbox")))
                .when(outbox)
                .registrar(any());

        assertThatThrownBy(
                        () ->
                                servicio.crear(
                                                Alert.nueva(
                                                        vehicleId,
                                                        AlertType.SPEEDING,
                                                        AlertSeverity.HIGH))
                                        .block())
                .hasMessageContaining("insert outbox");

        assertThat(contar("alert")).isZero();
        assertThat(contar("outbox")).isZero();
    }
}
