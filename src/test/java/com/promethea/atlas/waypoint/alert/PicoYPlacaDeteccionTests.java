package com.promethea.atlas.waypoint.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.CalendarioDeFeriados;
import com.promethea.atlas.waypoint.alert.application.CambioDePicoYPlaca;
import com.promethea.atlas.waypoint.alert.application.CierreDePicoYPlaca;
import com.promethea.atlas.waypoint.alert.application.ConfiguracionDePicoYPlaca;
import com.promethea.atlas.waypoint.alert.application.DeteccionDeAlertas;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.alert.application.ReglasDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.r2dbc.core.DatabaseClient;

/**
 * Punta a punta del pico y placa: configuración, geometría, vehículo, feriados y outbox reales en
 * Postgres, con el reloj en manos de la prueba.
 */
@Import({
    TestcontainersConfiguration.class,
    RedisDePrueba.class,
    PicoYPlacaDeteccionTests.Reloj.class
})
@SpringBootTest
class PicoYPlacaDeteccionTests {

    /** Lunes 14 de diciembre de 2026 a las 07:00 en Ecuador. */
    private static final Instant LUNES_7 = Instant.parse("2026-12-14T12:00:00Z");

    private static final AtomicReference<Instant> AHORA = new AtomicReference<>(LUNES_7);

    @TestConfiguration(proxyBeanMethods = false)
    static class Reloj {

        @Bean
        @Primary
        Clock relojDePrueba() {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(ZoneId zona) {
                    return Clock.fixed(instant(), zona);
                }

                @Override
                public Instant instant() {
                    return AHORA.get();
                }
            };
        }
    }

    @Autowired DeteccionDeAlertas deteccion;
    @Autowired CierreDePicoYPlaca cierre;
    @Autowired ConfiguracionDePicoYPlaca configuracion;
    @Autowired CalendarioDeFeriados feriados;
    @Autowired ReglasDeAlerta reglas;
    @Autowired AlertRepository alertas;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReactiveStringRedisTemplate redis;

    private UUID zona;
    private UUID vehiculo;

    @BeforeEach
    void preparar() {
        restaurar();
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
        zona =
                uuid(
                        "INSERT INTO geofence (name, polygon) VALUES ('Perímetro',"
                            + " '[{\"lat\":-0.25,\"lon\":-78.55},{\"lat\":-0.25,\"lon\":-78.45},"
                            + "{\"lat\":-0.10,\"lon\":-78.45},{\"lat\":-0.10,\"lon\":-78.55}]')"
                            + " RETURNING id");
        vehiculo =
                uuid(
                        "INSERT INTO vehicle (plate, type, status) VALUES ('PBA1231', 'VAN',"
                                + " 'ACTIVE') RETURNING id");
        encender();
    }

    @AfterEach
    void restaurar() {
        AHORA.set(LUNES_7);
        limpiador.limpiar();
        reglas.invalidar();
        configuracion.invalidar();
        feriados.invalidar();
    }

    private UUID uuid(String sql) {
        return Objects.requireNonNull(
                db.sql(sql).map(fila -> fila.get("id", UUID.class)).one().block());
    }

    private void encender() {
        configuracion
                .guardar(
                        new CambioDePicoYPlaca(
                                true,
                                "HIGH",
                                zona.toString(),
                                List.of(new CambioDePicoYPlaca.Franja("06:00", "09:30")),
                                Map.of("MONDAY", List.of(1, 2)),
                                List.of("MOTORCYCLE")),
                        null)
                .block();
    }

    private void posicion(double lat, double velocidad) {
        posicionDe(AHORA.get(), lat, velocidad);
    }

    private void posicionDe(Instant momento, double lat, double velocidad) {
        deteccion
                .evaluar(
                        new PosicionEvaluada(
                                vehiculo,
                                OffsetDateTime.ofInstant(momento, ZoneOffset.UTC),
                                lat,
                                -78.50,
                                velocidad))
                .block();
    }

    private void dentro(double velocidad) {
        posicion(-0.18, velocidad);
    }

    private void fuera() {
        posicion(-0.40, 30);
    }

    private List<Alert> historial() {
        return Objects.requireNonNull(
                alertas.findByVehicleIdOrderByTriggeredAtDesc(vehiculo).collectList().block());
    }

    private List<Alert> abiertas() {
        return historial().stream().filter(a -> a.status() != AlertStatus.RESOLVED).toList();
    }

    @Test
    void abreAlCircularEnLaZonaYCierraAlSalirNoAlDetenerse() {
        dentro(30);

        assertThat(abiertas())
                .singleElement()
                .satisfies(
                        a -> {
                            assertThat(a.type()).isEqualTo(AlertType.PICO_Y_PLACA);
                            assertThat(a.severity()).isEqualTo(AlertSeverity.HIGH);
                        });

        dentro(0);
        dentro(30);
        assertThat(historial()).hasSize(1);
        assertThat(abiertas()).hasSize(1);

        fuera();
        assertThat(abiertas()).isEmpty();
        assertThat(
                        db.sql(
                                        "SELECT concat(event_type, ' ',"
                                                + " payload::json->>'schemaVersion', ' ',"
                                                + " payload::json->>'type') AS e FROM outbox"
                                                + " ORDER BY created_at")
                                .map(fila -> fila.get("e", String.class))
                                .all()
                                .collectList()
                                .block())
                .containsExactly("ALERT_CREATED 4 PICO_Y_PLACA", "ALERT_RESOLVED 4 PICO_Y_PLACA");
    }

    @Test
    void laColaAtrasadaDelCelularNoParteElEpisodioEnDosAlertas() {
        dentro(30);

        posicionDe(LUNES_7.minusSeconds(4200), -0.18, 30);
        posicionDe(LUNES_7.minusSeconds(600), -0.40, 30);
        dentro(30);

        assertThat(historial()).hasSize(1);
        assertThat(abiertas()).hasSize(1);
    }

    @Test
    void elBarridoCierraAlTerminarLaFranjaSinNuevasPosiciones() {
        dentro(30);

        cierre.barrer().block();
        assertThat(abiertas()).hasSize(1);

        AHORA.set(Instant.parse("2026-12-14T14:30:00Z"));
        cierre.barrer().block();

        assertThat(abiertas()).isEmpty();
    }

    @Test
    void unaSuspensionNuevaCierraLaAbiertaYEvitaOtra() {
        dentro(30);

        feriados.crear(
                        new com.promethea.atlas.waypoint.alert.application.CambioDeFeriado(
                                "2026-12-14", "Paro", "SUSPENSION"))
                .block();
        cierre.barrer().block();
        dentro(30);

        assertThat(historial()).hasSize(1);
        assertThat(abiertas()).isEmpty();
    }

    @Test
    void unaCargaMasivaSeVeEnseguidaAunqueElDiaYaEstuvieraLeido() {
        dentro(30);

        feriados.cargar(
                        List.of(
                                new com.promethea.atlas.waypoint.alert.application.CambioDeFeriado(
                                        "2026-12-14", "Paro", "SUSPENSION")),
                        "SKIP")
                .block();
        cierre.barrer().block();
        dentro(30);

        assertThat(historial()).hasSize(1);
        assertThat(abiertas()).isEmpty();
    }

    @Test
    void elTipoExcluidoYLaZonaDesactivadaNoAbren() {
        db.sql("UPDATE vehicle SET type = 'MOTORCYCLE'").fetch().rowsUpdated().block();
        dentro(30);
        assertThat(historial()).isEmpty();

        db.sql("UPDATE vehicle SET type = 'VAN'").fetch().rowsUpdated().block();
        db.sql("UPDATE geofence SET active = false").fetch().rowsUpdated().block();
        // Pasa la vigencia de la caché del vehículo.
        AHORA.set(LUNES_7.plusSeconds(60));
        dentro(30);

        assertThat(historial()).isEmpty();
    }
}
