package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/**
 * La deduplicación de alertas es del esquema: el índice único parcial {@code
 * uk_alert_abierta_por_vehiculo_tipo} impide dos abiertas del mismo tipo por vehículo. Estas
 * pruebas verifican también que resolver una libera el hueco para la siguiente, que es la razón de
 * existir del estado {@code RESOLVED}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AlertRepositoryTests {

    @Autowired DatabaseCleaner limpiador;

    @Autowired AlertRepository alertas;

    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseClient db;

    VehicleRow vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("ALR001", "VAN", 1000)).block();
    }

    @Test
    void noAdmiteDosAlertasAbiertasDelMismoTipo() {
        alertas.save(Alert.nueva(vehiculo.id(), AlertType.SPEEDING, AlertSeverity.HIGH)).block();

        StepVerifier.create(
                        alertas.save(
                                Alert.nueva(vehiculo.id(), AlertType.SPEEDING, AlertSeverity.LOW)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void admiteDosAlertasAbiertasDeTiposDistintos() {
        alertas.save(Alert.nueva(vehiculo.id(), AlertType.SPEEDING, AlertSeverity.HIGH)).block();
        alertas.save(Alert.nueva(vehiculo.id(), AlertType.LONG_STOP, AlertSeverity.LOW)).block();

        StepVerifier.create(alertas.findAbiertas(10, 0)).expectNextCount(2).verifyComplete();
    }

    @Test
    void reconocerNoLiberaLaDeduplicacion() {
        Alert activa =
                alertas.save(
                                Alert.nueva(
                                        vehiculo.id(),
                                        AlertType.GEOFENCE_EXIT,
                                        AlertSeverity.MEDIUM))
                        .block();
        Alert reconocida =
                alertas.save(activa.reconocida(supervisor(), OffsetDateTime.now(ZoneOffset.UTC)))
                        .block();

        assertThat(reconocida.status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        assertThat(reconocida.acknowledgedBy()).isNotNull();

        StepVerifier.create(
                        alertas.save(
                                Alert.nueva(
                                        vehiculo.id(), AlertType.GEOFENCE_EXIT, AlertSeverity.LOW)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void resolverLiberaElHuecoParaUnEpisodioNuevo() {
        Alert primera =
                alertas.save(Alert.nueva(vehiculo.id(), AlertType.NO_SIGNAL, AlertSeverity.HIGH))
                        .block();
        alertas.save(primera.resuelta(OffsetDateTime.now(ZoneOffset.UTC))).block();

        Alert segunda =
                alertas.save(Alert.nueva(vehiculo.id(), AlertType.NO_SIGNAL, AlertSeverity.HIGH))
                        .block();

        assertThat(segunda.id()).isNotEqualTo(primera.id());
        StepVerifier.create(alertas.findAbierta(vehiculo.id(), AlertType.NO_SIGNAL))
                .assertNext(a -> assertThat(a.id()).isEqualTo(segunda.id()))
                .verifyComplete();
    }

    /**
     * Quien reconoce tiene que existir en {@code app_user}: lo exige {@code
     * fk_alert_acknowledged_by} (G-WPT-013). Se inserta por SQL para no depender del módulo {@code
     * security}.
     */
    private UUID supervisor() {
        return Objects.requireNonNull(
                db.sql(
                                "INSERT INTO app_user (email, full_name, password_hash, role)"
                                        + " VALUES ('supervisor@flota.test', 'Supervisor', 'x',"
                                        + " 'SUPERVISOR') RETURNING id")
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }
}
