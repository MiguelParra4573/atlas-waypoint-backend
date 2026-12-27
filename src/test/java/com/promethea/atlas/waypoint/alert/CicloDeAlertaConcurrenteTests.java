package com.promethea.atlas.waypoint.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.alert.application.ReconocimientoMultiple;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertNotActiveException;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

/**
 * Dos escrituras a la vez sobre la misma alerta, con Postgres real. La primera se deja sin
 * confirmar hasta que la segunda está esperando su bloqueo, así el cruce se da siempre.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CicloDeAlertaConcurrenteTests {

    private static final Duration ESPERA = Duration.ofSeconds(10);

    @Autowired AlertService servicio;
    @Autowired AlertRepository alertas;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired TransactionalOperator transaccion;

    VehicleRow vehiculo;
    Alert alerta;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("CNC001", "VAN", 1000)).block();
        alerta = guardar(AlertType.SPEEDING);
    }

    @Test
    void unCierreSimultaneoNoBorraQuienReconocio() {
        UUID usuario = usuario("operador@flota.test");

        cruzar(servicio.reconocer(idDe(alerta), usuario), servicio.resolver(idDe(alerta)));

        Alert enBase = Objects.requireNonNull(alertas.findById(idDe(alerta)).block());
        assertThat(enBase.status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(enBase.acknowledgedBy()).isEqualTo(usuario);
        assertThat(enBase.acknowledgedAt()).isNotNull();
        assertThat(eventos("ALERT_ACKNOWLEDGED")).isEqualTo(1);
        assertThat(eventos("ALERT_RESOLVED")).isEqualTo(1);
    }

    @Test
    void elCierrePorTipoTampocoBorraElReconocimiento() {
        UUID usuario = usuario("operador@flota.test");

        cruzar(
                servicio.reconocer(idDe(alerta), usuario),
                servicio.resolverAbierta(vehiculo.id(), AlertType.SPEEDING));

        Alert enBase = Objects.requireNonNull(alertas.findById(idDe(alerta)).block());
        assertThat(enBase.status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(enBase.acknowledgedBy()).isEqualTo(usuario);
    }

    @Test
    void dosCierresSimultaneosPublicanUnSoloEvento() {
        cruzar(servicio.resolver(idDe(alerta)), servicio.resolver(idDe(alerta)));

        assertThat(eventos("ALERT_RESOLVED")).isEqualTo(1);
    }

    @Test
    void reconocerUnaQueSeEstaCerrandoDaConflicto() {
        UUID usuario = usuario("operador@flota.test");

        Throwable fallo =
                cruzar(servicio.resolver(idDe(alerta)), servicio.reconocer(idDe(alerta), usuario));

        assertThat(fallo).isInstanceOf(AlertNotActiveException.class);
        Alert enBase = Objects.requireNonNull(alertas.findById(idDe(alerta)).block());
        assertThat(enBase.acknowledgedBy()).isNull();
    }

    @Test
    void deDosLotesALaVezCadaAlertaLaGanaUnSoloUsuario() {
        Alert segunda = guardar(AlertType.LONG_STOP);
        Alert tercera = guardar(AlertType.NO_SIGNAL);
        UUID uno = usuario("uno@flota.test");
        UUID otro = usuario("otro@flota.test");
        AtomicReference<ReconocimientoMultiple> delUno = new AtomicReference<>();
        AtomicReference<ReconocimientoMultiple> delOtro = new AtomicReference<>();

        Throwable fallo =
                cruzar(
                        servicio.reconocerVarias(List.of(idDe(alerta), idDe(segunda)), uno)
                                .doOnNext(delUno::set),
                        servicio.reconocerVarias(List.of(idDe(segunda), idDe(tercera)), otro)
                                .doOnNext(delOtro::set));

        assertThat(fallo).isNull();
        assertThat(delUno.get().reconocidas()).containsExactly(idDe(alerta), idDe(segunda));
        assertThat(delOtro.get().reconocidas()).containsExactly(idDe(tercera));
        assertThat(delOtro.get().omitidas()).containsExactly(idDe(segunda));
        assertThat(alertas.findById(idDe(segunda)).block().acknowledgedBy()).isEqualTo(uno);
        assertThat(eventos("ALERT_ACKNOWLEDGED")).isEqualTo(3);
    }

    @Test
    void unLoteYUnaBajaALaVezNoSeBloqueanMutuamente() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("CNC002", "VAN", 1000)).block();
        // La del id mayor va primero en la tabla y en el índice: sin ordenar, la baja la tomaría
        // antes que la del id menor.
        UUID mayor = insertar("ffffffff-0000-4000-8000-000000000000", "GEOFENCE_EXIT");
        UUID menor = insertar("00000000-0000-4000-8000-000000000000", "SPEEDING");
        UUID usuario = usuario("operador@flota.test");

        Throwable fallo =
                cruzar(
                        db.sql("SELECT id FROM alert WHERE id = :id FOR UPDATE")
                                .bind("id", menor)
                                .fetch()
                                .one(),
                        servicio.resolverPorBaja(vehiculo.id()),
                        servicio.reconocerVarias(List.of(menor, mayor), usuario));

        assertThat(fallo).isNull();
        assertThat(eventos("ALERT_ACKNOWLEDGED")).isEqualTo(2);
        assertThat(eventos("ALERT_RESOLVED")).isEqualTo(2);
    }

    private Throwable cruzar(Mono<?> primera, Mono<?> segunda) {
        return cruzar(primera, segunda, Mono.empty());
    }

    /**
     * Ejecuta {@code primera} dentro de una transacción abierta, lanza {@code segunda}, espera a
     * que quede bloqueada y recién entonces ejecuta {@code resto} y confirma la primera. Devuelve
     * el error de la segunda, o nulo si terminó bien.
     */
    private Throwable cruzar(Mono<?> primera, Mono<?> segunda, Mono<?> resto) {
        Sinks.Empty<Void> escrita = Sinks.empty();
        Sinks.Empty<Void> confirmar = Sinks.empty();
        CompletableFuture<?> a =
                transaccion
                        .transactional(
                                primera.then(Mono.fromRunnable(escrita::tryEmitEmpty))
                                        .then(confirmar.asMono())
                                        .then(resto))
                        .toFuture();
        escrita.asMono().block(ESPERA);

        CompletableFuture<Throwable> b =
                segunda.then(Mono.<Throwable>empty())
                        .onErrorResume(error -> Mono.just(error))
                        .toFuture();
        esperarBloqueo();
        confirmar.tryEmitEmpty();

        a.join();
        return b.join();
    }

    private void esperarBloqueo() {
        db.sql("SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'")
                .map(fila -> fila.get(0, Long.class))
                .one()
                .filter(bloqueadas -> bloqueadas > 0)
                .repeatWhenEmpty(intentos -> intentos.delayElements(Duration.ofMillis(20)))
                .block(ESPERA);
    }

    private Alert guardar(AlertType tipo) {
        return Objects.requireNonNull(
                alertas.save(Alert.nueva(vehiculo.id(), tipo, AlertSeverity.HIGH)).block());
    }

    private UUID insertar(String id, String tipo) {
        db.sql(
                        "INSERT INTO alert (id, vehicle_id, type, severity, status)"
                                + " VALUES (CAST(:id AS uuid), :vehiculo, :tipo, 'HIGH', 'ACTIVE')")
                .bind("id", id)
                .bind("vehiculo", vehiculo.id())
                .bind("tipo", tipo)
                .then()
                .block();
        return UUID.fromString(id);
    }

    private static UUID idDe(Alert alerta) {
        return Objects.requireNonNull(alerta.id());
    }

    private long eventos(String tipo) {
        return Objects.requireNonNull(
                db.sql("SELECT count(*) FROM outbox WHERE event_type = :tipo")
                        .bind("tipo", tipo)
                        .map(fila -> fila.get(0, Long.class))
                        .one()
                        .block());
    }

    private UUID usuario(String email) {
        return Objects.requireNonNull(
                db.sql(
                                "INSERT INTO app_user (email, full_name, password_hash, role)"
                                        + " VALUES (:email, 'Operador', 'x', 'DESPACHADOR')"
                                        + " RETURNING id")
                        .bind("email", email)
                        .map(fila -> fila.get("id", UUID.class))
                        .one()
                        .block());
    }
}
