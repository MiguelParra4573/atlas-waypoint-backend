package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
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

/** Prueba de integración del adaptador con Postgres real. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AlertStoreAdapterTests {

    @Autowired AlertStoreAdapter adaptador;
    @Autowired AlertRepository repositorio;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    VehicleRow vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("ADP001", "VAN", 1000)).block();
    }

    @Test
    void reconocerSoloSiEstaActiva() {
        Alert alerta = guardar(AlertType.SPEEDING);
        UUID primero = usuario("primero@flota.test");
        UUID segundo = usuario("segundo@flota.test");
        OffsetDateTime momento = OffsetDateTime.now(ZoneOffset.UTC);

        StepVerifier.create(adaptador.reconocerSiActiva(alerta.id(), primero, momento))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(adaptador.reconocerSiActiva(alerta.id(), segundo, momento))
                .expectNext(false)
                .verifyComplete();

        Alert enBase = Objects.requireNonNull(repositorio.findById(alerta.id()).block());
        assertThat(enBase.status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        assertThat(enBase.acknowledgedBy()).isEqualTo(primero);
        assertThat(enBase.acknowledgedAt()).isNotNull();
    }

    @Test
    void reconocidaSigueBloqueandoOtraDelMismoTipo() {
        Alert alerta = guardar(AlertType.SPEEDING);
        adaptador
                .reconocerSiActiva(
                        alerta.id(), usuario("op@flota.test"), OffsetDateTime.now(ZoneOffset.UTC))
                .block();

        StepVerifier.create(
                        repositorio.save(
                                Alert.nueva(vehiculo.id(), AlertType.SPEEDING, AlertSeverity.LOW)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void abiertasSinResueltasYPorFechaDescendente() {
        Alert vieja = guardar(AlertType.SPEEDING);
        Alert resuelta = guardar(AlertType.LONG_STOP);
        repositorio.save(resuelta.resuelta(OffsetDateTime.now(ZoneOffset.UTC))).block();
        Alert nueva = guardar(AlertType.NO_SIGNAL);

        StepVerifier.create(adaptador.abiertas(new PageParams(0, 50)).collectList())
                .assertNext(
                        lista ->
                                assertThat(lista)
                                        .extracting(Alert::id)
                                        .containsExactly(nueva.id(), vieja.id()))
                .verifyComplete();
        StepVerifier.create(adaptador.contarAbiertas()).expectNext(2L).verifyComplete();
    }

    @Test
    void historialIncluyeLasCerradas() {
        guardar(AlertType.SPEEDING);
        Alert cerrada = guardar(AlertType.LONG_STOP);
        guardar(AlertType.NO_SIGNAL);
        repositorio.save(cerrada.resuelta(OffsetDateTime.now(ZoneOffset.UTC))).block();

        StepVerifier.create(adaptador.historialDe(vehiculo.id()).collectList())
                .assertNext(
                        lista -> {
                            assertThat(lista).hasSize(3);
                            Alert resuelta =
                                    lista.stream()
                                            .filter(a -> a.status() == AlertStatus.RESOLVED)
                                            .findFirst()
                                            .orElseThrow();
                            assertThat(resuelta.triggeredAt()).isNotNull();
                            assertThat(resuelta.resolvedAt()).isNotNull();
                        })
                .verifyComplete();
    }

    @Test
    void resolverLiberaLaDeduplicacion() {
        Alert primera = guardar(AlertType.SPEEDING);
        repositorio.save(primera.resuelta(OffsetDateTime.now(ZoneOffset.UTC))).block();

        guardar(AlertType.SPEEDING);

        List<Alert> todas =
                repositorio
                        .findByVehicleIdOrderByTriggeredAtDesc(vehiculo.id())
                        .collectList()
                        .block();
        assertThat(todas)
                .extracting(Alert::status)
                .containsExactlyInAnyOrder(AlertStatus.RESOLVED, AlertStatus.ACTIVE);
    }

    private Alert guardar(AlertType tipo) {
        return Objects.requireNonNull(
                repositorio.save(Alert.nueva(vehiculo.id(), tipo, AlertSeverity.HIGH)).block());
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

    private static final MotivoDeAlerta MOTIVO =
            MotivoDeAlerta.en(new PuntoGeo(-0.18, -78.48)).conMedida(100, 80d).conZona("Centro");

    private Alert conMotivo(AlertType tipo, MotivoDeAlerta motivo) {
        return Objects.requireNonNull(
                repositorio
                        .save(
                                Alert.nueva(vehiculo.id(), tipo, AlertSeverity.HIGH)
                                        .conMotivo(motivo))
                        .block());
    }

    private Alert leida(Alert alerta) {
        return Objects.requireNonNull(repositorio.findById(alerta.id()).block());
    }

    @Test
    void elMotivoVaYVuelveDeLaBaseConYSinDatos() {
        Alert completa = conMotivo(AlertType.SPEEDING, MOTIVO);
        Alert vacia = guardar(AlertType.LONG_STOP);

        assertThat(leida(completa).motivo()).isEqualTo(MOTIVO);
        assertThat(leida(vacia).motivo()).isEqualTo(MotivoDeAlerta.vacio());
        StepVerifier.create(adaptador.historialDe(vehiculo.id()).collectList())
                .assertNext(
                        lista ->
                                assertThat(lista)
                                        .extracting(Alert::motivo)
                                        .containsExactlyInAnyOrder(MOTIVO, MotivoDeAlerta.vacio()))
                .verifyComplete();
    }

    @Test
    void laMedidaSubeYNuncaBaja() {
        Alert alerta = conMotivo(AlertType.SPEEDING, MOTIVO);
        OffsetDateTime momento = OffsetDateTime.now(ZoneOffset.UTC);

        adaptador.refrescarSubiendoMedida(alerta.id(), momento, 130, 80).block();
        adaptador.refrescarSubiendoMedida(alerta.id(), momento, 90, 80).block();

        assertThat(leida(alerta).motivo()).isEqualTo(MOTIVO.conMedida(130, 80d));
    }

    @Test
    void laMedidaNoSubeFrenteAOtroLimite() {
        Alert alerta = conMotivo(AlertType.SPEEDING, MOTIVO);

        adaptador
                .refrescarSubiendoMedida(alerta.id(), OffsetDateTime.now(ZoneOffset.UTC), 130, 100)
                .block();

        assertThat(leida(alerta).motivo()).isEqualTo(MOTIVO);
    }

    @Test
    void unaAlertaSinMedidaSigueSinElla() {
        Alert antigua = guardar(AlertType.SPEEDING);

        adaptador
                .refrescarSubiendoMedida(antigua.id(), OffsetDateTime.now(ZoneOffset.UTC), 130, 80)
                .block();

        assertThat(leida(antigua).motivo().measuredValue()).isNull();
    }

    @Test
    void repetirNoReabreUnaResueltaNiPierdeElReconocimiento() {
        Alert reconocida = conMotivo(AlertType.SPEEDING, MOTIVO);
        Alert resuelta = conMotivo(AlertType.LONG_STOP, MOTIVO);
        UUID operador = usuario("repite@flota.test");
        OffsetDateTime momento = OffsetDateTime.now(ZoneOffset.UTC);
        adaptador.reconocerSiActiva(reconocida.id(), operador, momento).block();
        repositorio.save(resuelta.resuelta(momento)).block();

        adaptador.refrescarSubiendoMedida(reconocida.id(), momento, 130, 80).block();
        adaptador.refrescarSubiendoMedida(resuelta.id(), momento, 130, 80).block();

        assertThat(leida(reconocida).status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
        assertThat(leida(reconocida).acknowledgedBy()).isEqualTo(operador);
        assertThat(leida(resuelta).status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(leida(resuelta).motivo()).isEqualTo(MOTIVO);
    }

    @Test
    void resolverDeVehiculoCierraSoloLasAbiertasYConservaElReconocimiento() {
        Alert reconocida = conMotivo(AlertType.SPEEDING, MOTIVO);
        guardar(AlertType.LONG_STOP);
        Alert yaCerrada = guardar(AlertType.NO_SIGNAL);
        UUID operador = usuario("baja@flota.test");
        OffsetDateTime antes = OffsetDateTime.parse("2026-12-01T10:00:00Z");
        adaptador.reconocerSiActiva(reconocida.id(), operador, antes).block();
        repositorio.save(yaCerrada.resuelta(antes)).block();

        StepVerifier.create(
                        adaptador
                                .resolverDeVehiculo(
                                        vehiculo.id(), OffsetDateTime.now(ZoneOffset.UTC))
                                .collectList())
                .assertNext(
                        cerradas -> {
                            assertThat(cerradas)
                                    .hasSize(2)
                                    .allSatisfy(
                                            a -> {
                                                assertThat(a.status())
                                                        .isEqualTo(AlertStatus.RESOLVED);
                                                assertThat(a.resolvedAt()).isNotNull();
                                            });
                            assertThat(cerradas)
                                    .filteredOn(a -> a.type() == AlertType.SPEEDING)
                                    .singleElement()
                                    .satisfies(
                                            a -> {
                                                assertThat(a.acknowledgedBy()).isEqualTo(operador);
                                                assertThat(a.motivo()).isEqualTo(MOTIVO);
                                            });
                        })
                .verifyComplete();
        assertThat(leida(yaCerrada).resolvedAt()).isEqualTo(antes);
        StepVerifier.create(adaptador.contarAbiertas()).expectNext(0L).verifyComplete();
    }
}
