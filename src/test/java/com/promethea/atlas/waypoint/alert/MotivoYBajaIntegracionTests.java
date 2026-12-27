package com.promethea.atlas.waypoint.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.alert.application.CierreDeReglasPropias;
import com.promethea.atlas.waypoint.alert.application.DeteccionDeAlertas;
import com.promethea.atlas.waypoint.alert.application.DeteccionDeSinSenal;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import com.promethea.atlas.waypoint.fleet.application.VehicleService;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

/** El motivo de la alerta y la baja del vehículo, de punta a punta: motor, fleet, base y outbox. */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest
class MotivoYBajaIntegracionTests {

    private static final double DENTRO = -0.18;
    private static final double FUERA = -0.40;
    private static final double LON = -78.50;

    @Autowired DeteccionDeAlertas deteccion;
    @Autowired DeteccionDeSinSenal sinSenal;
    @Autowired CierreDeReglasPropias cierreDeReglas;
    @Autowired AlertService servicio;
    @Autowired VehicleService flota;
    @Autowired AlertRepository alertas;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReactiveStringRedisTemplate redis;
    @Autowired ReactiveTransactionManager transacciones;

    private final OffsetDateTime inicio = OffsetDateTime.now(ZoneOffset.UTC).minusMinutes(30);
    private int lecturas;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
    }

    private UUID uuid(String sql) {
        return Objects.requireNonNull(
                db.sql(sql).map(fila -> fila.get("id", UUID.class)).one().block());
    }

    private void sql(String sentencia) {
        db.sql(sentencia).fetch().rowsUpdated().block();
    }

    private UUID vehiculo(String placa, String estado) {
        return uuid(
                "INSERT INTO vehicle (plate, type, status) VALUES ('"
                        + placa
                        + "', 'VAN', '"
                        + estado
                        + "') RETURNING id");
    }

    private void zonaAsignada(UUID vehiculo, String nombre, int limite) {
        UUID geocerca =
                uuid(
                        "INSERT INTO geofence (name, polygon, speed_limit_kmh) VALUES ('"
                                + nombre
                                + "', '[{\"lat\":-0.25,\"lon\":-78.55},{\"lat\":-0.25,"
                                + "\"lon\":-78.45},{\"lat\":-0.10,\"lon\":-78.45},"
                                + "{\"lat\":-0.10,\"lon\":-78.55}]', "
                                + limite
                                + ") RETURNING id");
        sql(
                "INSERT INTO vehicle_geofence (vehicle_id, geofence_id) VALUES ('"
                        + vehiculo
                        + "', '"
                        + geocerca
                        + "')");
    }

    private void posicion(UUID vehiculo, double lat, double velocidad) {
        deteccion
                .evaluar(
                        new PosicionEvaluada(
                                vehiculo, inicio.plusSeconds(++lecturas), lat, LON, velocidad))
                .block();
    }

    private List<Alert> historial(UUID vehiculo) {
        return Objects.requireNonNull(
                alertas.findByVehicleIdOrderByTriggeredAtDesc(vehiculo).collectList().block());
    }

    private Alert unica(UUID vehiculo, AlertType tipo) {
        List<Alert> delTipo = historial(vehiculo).stream().filter(a -> a.type() == tipo).toList();
        assertThat(delTipo).hasSize(1);
        return delTipo.get(0);
    }

    private long eventos(String tipo) {
        return Objects.requireNonNull(
                db.sql("SELECT count(*) AS n FROM outbox WHERE event_type = :tipo")
                        .bind("tipo", tipo)
                        .map(fila -> fila.get("n", Long.class))
                        .one()
                        .block());
    }

    private Alert abrir(UUID vehiculo, AlertType tipo) {
        return Objects.requireNonNull(
                servicio.crear(Alert.nueva(vehiculo, tipo, AlertSeverity.HIGH)).block());
    }

    @Test
    void laVelocidadGuardaZonaYLimiteYSoloSube() {
        UUID vehiculo = vehiculo("PBA1001", "ACTIVE");
        zonaAsignada(vehiculo, "Centro", 60);

        IntStream.range(0, 3).forEach(i -> posicion(vehiculo, DENTRO, 100));

        assertThat(unica(vehiculo, AlertType.SPEEDING).motivo())
                .isEqualTo(
                        MotivoDeAlerta.en(new PuntoGeo(DENTRO, LON))
                                .conMedida(100, 60d)
                                .conZona("Centro"));

        posicion(vehiculo, DENTRO, 130);
        posicion(vehiculo, DENTRO, 90);

        assertThat(unica(vehiculo, AlertType.SPEEDING).motivo().measuredValue()).isEqualTo(130);
        assertThat(eventos("ALERT_CREATED")).isOne();
    }

    @Test
    void alSalirDeSuUnicaZonaGuardaSuNombreYElLugar() {
        UUID vehiculo = vehiculo("PBA1002", "ACTIVE");
        zonaAsignada(vehiculo, "Centro", 60);

        posicion(vehiculo, FUERA, 30);

        assertThat(unica(vehiculo, AlertType.GEOFENCE_EXIT).motivo())
                .isEqualTo(MotivoDeAlerta.en(new PuntoGeo(FUERA, LON)).conZona("Centro"));
    }

    @Test
    void sinSenalGuardaLosMinutosElUmbralYLaUltimaPosicion() {
        UUID vehiculo = vehiculo("PBA1003", "ACTIVE");
        sql(
                "INSERT INTO position (vehicle_id, ts, lat, lon, speed_kmh) VALUES ('"
                        + vehiculo
                        + "', now() - interval '5 minutes', -0.18, -78.50, 40)");

        sinSenal.barrer().block();

        MotivoDeAlerta motivo = unica(vehiculo, AlertType.NO_SIGNAL).motivo();
        assertThat(motivo.measuredValue()).isBetween(5.0, 6.0);
        assertThat(motivo.thresholdValue()).isEqualTo(1.0);
        assertThat(motivo.punto()).isEqualTo(new PuntoGeo(-0.18, -78.50));
    }

    @Test
    void laBajaCierraSusAlertasConUnEventoPorCadaUna() {
        UUID vehiculo = vehiculo("PBA1004", "IDLE");
        UUID otro = vehiculo("PBA1005", "IDLE");
        abrir(vehiculo, AlertType.SPEEDING);
        abrir(vehiculo, AlertType.LONG_STOP);
        abrir(otro, AlertType.SPEEDING);

        flota.retirar(vehiculo).block();

        assertThat(historial(vehiculo))
                .hasSize(2)
                .allSatisfy(
                        a -> {
                            assertThat(a.status()).isEqualTo(AlertStatus.RESOLVED);
                            assertThat(a.resolvedAt()).isNotNull();
                        });
        assertThat(unica(otro, AlertType.SPEEDING).status()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(eventos("ALERT_RESOLVED")).isEqualTo(2);
    }

    @Test
    void unVehiculoDeBajaQueSigueEnviandoNoGeneraNada() {
        UUID vehiculo = vehiculo("PBA1006", "IDLE");
        zonaAsignada(vehiculo, "Centro", 60);
        // Deja al vehículo en la caché como operativo: la baja la pilla desactualizada.
        posicion(vehiculo, DENTRO, 30);

        flota.retirar(vehiculo).block();
        IntStream.range(0, 5).forEach(i -> posicion(vehiculo, DENTRO, 120));
        posicion(vehiculo, FUERA, 30);
        sql(
                "INSERT INTO position (vehicle_id, ts, lat, lon, speed_kmh) VALUES ('"
                        + vehiculo
                        + "', now() - interval '5 minutes', -0.18, -78.50, 40)");
        sinSenal.barrer().block();
        cierreDeReglas.barrer().block();

        assertThat(historial(vehiculo)).isEmpty();
        assertThat(
                        servicio.crear(
                                        Alert.nueva(
                                                vehiculo, AlertType.NO_SIGNAL, AlertSeverity.LOW))
                                .blockOptional())
                .isEmpty();
        assertThat(eventos("ALERT_CREATED")).isZero();
    }

    @Test
    void crearMientrasSeDaDeBajaEsperaYNoCrea() {
        UUID vehiculo = vehiculo("PBA1007", "IDLE");
        TransactionalOperator tx = TransactionalOperator.create(transacciones);

        Mono<Boolean> baja =
                tx.transactional(
                                flota.retirar(vehiculo)
                                        .delayElement(Duration.ofSeconds(1))
                                        .thenReturn(true))
                        .single();
        Mono<Boolean> creacion =
                Mono.delay(Duration.ofMillis(300))
                        .then(
                                servicio.crear(
                                        Alert.nueva(
                                                vehiculo, AlertType.SPEEDING, AlertSeverity.HIGH)))
                        .hasElement();

        var resultado = Objects.requireNonNull(Mono.zip(baja, creacion).block());

        assertThat(resultado.getT2()).isFalse();
        assertThat(historial(vehiculo)).isEmpty();
    }

    @Test
    void darDeBajaMientrasSeCreaEsperaYCierraLaCreada() {
        UUID vehiculo = vehiculo("PBA1008", "IDLE");
        TransactionalOperator tx = TransactionalOperator.create(transacciones);

        Mono<Alert> creacion =
                tx.transactional(
                                servicio.crear(
                                                Alert.nueva(
                                                        vehiculo,
                                                        AlertType.SPEEDING,
                                                        AlertSeverity.HIGH))
                                        .delayElement(Duration.ofSeconds(1)))
                        .single();
        Mono<Boolean> baja =
                Mono.delay(Duration.ofMillis(300)).then(flota.retirar(vehiculo)).hasElement();

        Mono.zip(creacion, baja).block();

        assertThat(unica(vehiculo, AlertType.SPEEDING).status()).isEqualTo(AlertStatus.RESOLVED);
    }

    @Test
    void siElCierreFallaElVehiculoNoQuedaDeBaja() {
        UUID vehiculo = vehiculo("PBA1009", "IDLE");
        abrir(vehiculo, AlertType.SPEEDING);
        // El aviso de resolución no se puede escribir: la transacción entera debe deshacerse.
        sql(
                "ALTER TABLE outbox ADD CONSTRAINT ck_prueba_sin_resueltas"
                        + " CHECK (event_type <> 'ALERT_RESOLVED') NOT VALID");
        try {
            assertThat(flota.retirar(vehiculo).map(v -> true).onErrorReturn(false).block())
                    .isFalse();
        } finally {
            sql("ALTER TABLE outbox DROP CONSTRAINT ck_prueba_sin_resueltas");
        }

        assertThat(unica(vehiculo, AlertType.SPEEDING).status()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(
                        db.sql("SELECT status FROM vehicle WHERE id = :id")
                                .bind("id", vehiculo)
                                .map(fila -> fila.get("status", String.class))
                                .one()
                                .block())
                .isEqualTo("IDLE");
    }
}
