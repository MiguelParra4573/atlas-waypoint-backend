package com.promethea.atlas.waypoint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.alert.application.CambioDeHorario;
import com.promethea.atlas.waypoint.alert.application.CambioDeRegla;
import com.promethea.atlas.waypoint.alert.application.CambioDeReglaPropia;
import com.promethea.atlas.waypoint.alert.application.CierreDeReglasPropias;
import com.promethea.atlas.waypoint.alert.application.DeteccionDeAlertas;
import com.promethea.atlas.waypoint.alert.application.PosicionEvaluada;
import com.promethea.atlas.waypoint.alert.application.ReglasDeAlerta;
import com.promethea.atlas.waypoint.alert.application.ReglasPropias;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.alert.infrastructure.persistence.AlertRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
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
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Flux;

/**
 * Punta a punta de las reglas de zona y fuera de horario: base, Redis, geometría, vehículo y outbox
 * reales, con el reloj en manos de la prueba.
 */
@Import({
    TestcontainersConfiguration.class,
    RedisDePrueba.class,
    CondicionesDeReglaDeteccionTests.Reloj.class
})
@SpringBootTest
class CondicionesDeReglaDeteccionTests {

    /** Lunes 14 de diciembre de 2026 a las 07:00 en Ecuador. */
    private static final Instant LUNES_7 = Instant.parse("2026-12-14T12:00:00Z");

    private static final AtomicReference<Instant> AHORA = new AtomicReference<>(LUNES_7);

    private static final double DENTRO = -0.18;
    private static final double FUERA = -0.40;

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
    @Autowired CierreDeReglasPropias cierre;
    @Autowired ReglasPropias propias;
    @Autowired ReglasDeAlerta reglas;
    @Autowired AlertRepository alertas;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired ReactiveStringRedisTemplate redis;

    /** La auditoría fecha las alertas con este reloj, como en producción: es el mismo. */
    @MockitoBean(name = "offsetDateTimeProvider")
    DateTimeProvider fechas;

    private UUID vehiculo;

    @BeforeEach
    void preparar() {
        when(fechas.getNow())
                .thenAnswer(
                        i -> Optional.of(OffsetDateTime.ofInstant(AHORA.get(), ZoneOffset.UTC)));
        restaurar();
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();
        vehiculo =
                uuid(
                        "INSERT INTO vehicle (plate, type, status) VALUES ('PBA1231', 'VAN',"
                                + " 'ACTIVE') RETURNING id");
    }

    @AfterEach
    void restaurar() {
        AHORA.set(LUNES_7);
        limpiador.limpiar();
        reglas.invalidar();
    }

    private UUID uuid(String sql) {
        return Objects.requireNonNull(
                db.sql(sql).map(fila -> fila.get("id", UUID.class)).one().block());
    }

    private void sql(String sentencia) {
        db.sql(sentencia).fetch().rowsUpdated().block();
    }

    /** Un cuadrado alrededor del punto {@code DENTRO}. */
    private UUID geocerca(String nombre) {
        return uuid(
                "INSERT INTO geofence (name, polygon) VALUES ('"
                        + nombre
                        + "', '[{\"lat\":-0.25,\"lon\":-78.55},{\"lat\":-0.25,\"lon\":-78.45},"
                        + "{\"lat\":-0.10,\"lon\":-78.45},{\"lat\":-0.10,\"lon\":-78.55}]')"
                        + " RETURNING id");
    }

    private static CambioDeHorario lunes(String inicio, String fin) {
        return new CambioDeHorario(List.of("MONDAY"), inicio, fin);
    }

    private static CambioDeReglaPropia zona(
            String nombre, UUID geocerca, CambioDeHorario horario, boolean activa) {
        return new CambioDeReglaPropia(
                "ZONE_ENTRY",
                nombre,
                List.of("VAN"),
                new CambioDeRegla(activa, "HIGH", null, null, null, null),
                geocerca.toString(),
                horario);
    }

    private static CambioDeReglaPropia fueraDeHorario(String inicio, String fin) {
        return new CambioDeReglaPropia(
                "OFF_HOURS",
                "Antes de las nueve",
                List.of("VAN"),
                new CambioDeRegla(true, "LOW", null, null, null, null),
                null,
                lunes(inicio, fin));
    }

    private UUID crear(CambioDeReglaPropia cambio) {
        return Objects.requireNonNull(
                Objects.requireNonNull(propias.crear(cambio, null).block()).id());
    }

    private PosicionEvaluada lectura(Instant momento, double lat, Double velocidad) {
        return new PosicionEvaluada(
                vehiculo,
                OffsetDateTime.ofInstant(momento, ZoneOffset.UTC),
                lat,
                -78.50,
                velocidad);
    }

    private void posicion(double lat, Double velocidad) {
        deteccion.evaluar(lectura(AHORA.get(), lat, velocidad)).block();
    }

    private static void pasan(Duration cuanto) {
        AHORA.set(AHORA.get().plus(cuanto));
    }

    private List<Alert> historial(AlertType tipo) {
        return Objects.requireNonNull(
                alertas.findByVehicleIdOrderByTriggeredAtDesc(vehiculo)
                        .filter(a -> a.type() == tipo)
                        .collectList()
                        .block());
    }

    private List<Alert> abiertas(AlertType tipo) {
        return historial(tipo).stream().filter(a -> a.status() != AlertStatus.RESOLVED).toList();
    }

    private List<String> eventos() {
        return db.sql(
                        "SELECT concat_ws(' ', event_type, payload::json->>'schemaVersion',"
                                + " payload::json->>'type', payload::json->>'ruleName') AS e FROM"
                                + " outbox ORDER BY created_at")
                .map(fila -> fila.get("e", String.class))
                .all()
                .collectList()
                .block();
    }

    @Test
    void laZonaAbreAunqueEsteDetenidoRepiteSinDuplicarYCierraAlSalir() {
        UUID regla = crear(zona("Puerto", geocerca("Puerto"), null, true));

        posicion(DENTRO, 0d);

        assertThat(abiertas(AlertType.ZONE_ENTRY))
                .singleElement()
                .satisfies(
                        a -> {
                            assertThat(a.ruleId()).isEqualTo(regla);
                            assertThat(a.ruleName()).isEqualTo("Puerto");
                            assertThat(a.severity()).isEqualTo(AlertSeverity.HIGH);
                            assertThat(a.motivo())
                                    .isEqualTo(
                                            MotivoDeAlerta.en(new PuntoGeo(DENTRO, -78.50))
                                                    .conZona("Puerto"));
                        });

        pasan(Duration.ofSeconds(30));
        posicion(DENTRO, null);

        assertThat(historial(AlertType.ZONE_ENTRY))
                .singleElement()
                .satisfies(a -> assertThat(a.lastSeenAt().toInstant()).isEqualTo(AHORA.get()));

        posicion(FUERA, 30d);

        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();
        assertThat(eventos())
                .containsExactly(
                        "ALERT_CREATED 5 ZONE_ENTRY Puerto", "ALERT_RESOLVED 5 ZONE_ENTRY Puerto");
    }

    @Test
    void dosReglasDeZonaSobreElMismoVehiculoTienenCadaUnaSuAlerta() {
        UUID puerto = geocerca("Puerto");
        crear(zona("Puerto", puerto, null, true));
        UUID patio = geocerca("Patio");
        crear(zona("Patio", patio, null, true));

        posicion(DENTRO, 10d);
        posicion(DENTRO, 10d);

        assertThat(abiertas(AlertType.ZONE_ENTRY))
                .extracting(Alert::ruleName)
                .containsExactlyInAnyOrder("Puerto", "Patio");
        assertThat(historial(AlertType.ZONE_ENTRY)).hasSize(2);
    }

    @Test
    void lecturasSimultaneasDejanUnaSolaAlertaPorRegla() {
        crear(zona("Puerto", geocerca("Puerto"), null, true));
        crear(fueraDeHorario("06:00", "09:00"));

        for (int vuelta = 0; vuelta < 3; vuelta++) {
            Flux.range(0, 8)
                    .flatMap(i -> deteccion.evaluar(lectura(AHORA.get(), DENTRO, 20d)), 8)
                    .then()
                    .block();

            assertThat(abiertas(AlertType.ZONE_ENTRY)).hasSize(1);
            assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);
            sql("DELETE FROM alert");
        }
    }

    @Test
    void laZonaConHorarioSoloVigilaDentroDeEl() {
        crear(zona("Puerto", geocerca("Puerto"), lunes("08:00", "18:00"), true));

        posicion(DENTRO, 10d);
        assertThat(historial(AlertType.ZONE_ENTRY)).isEmpty();

        pasan(Duration.ofHours(1));
        posicion(DENTRO, 10d);
        assertThat(abiertas(AlertType.ZONE_ENTRY)).hasSize(1);
    }

    @Test
    void unaPosicionAtrasadaNoCierraLaDeZona() {
        crear(zona("Puerto", geocerca("Puerto"), null, true));
        posicion(DENTRO, 10d);

        deteccion.evaluar(lectura(LUNES_7.minusSeconds(121), FUERA, 30d)).block();
        assertThat(abiertas(AlertType.ZONE_ENTRY)).hasSize(1);

        deteccion.evaluar(lectura(LUNES_7.minusSeconds(120), FUERA, 30d)).block();
        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();
    }

    @Test
    void noAplicaAOtroTipoNiApagadaNiAUnVehiculoDeBaja() {
        UUID puerto = geocerca("Puerto");
        crear(zona("Apagada", puerto, null, false));
        posicion(DENTRO, 10d);
        assertThat(historial(AlertType.ZONE_ENTRY)).isEmpty();

        crear(zona("Puerto", puerto, null, true));
        sql("UPDATE vehicle SET type = 'CAR'");
        pasan(Duration.ofSeconds(11));
        posicion(DENTRO, 10d);
        assertThat(historial(AlertType.ZONE_ENTRY)).isEmpty();

        sql("UPDATE vehicle SET type = 'VAN', status = 'DECOMMISSIONED'");
        pasan(Duration.ofSeconds(11));
        posicion(DENTRO, 10d);
        assertThat(historial(AlertType.ZONE_ENTRY)).isEmpty();
    }

    @Test
    void fueraDeHorarioAbreDesdeCincoKilometrosPorHora() {
        UUID regla = crear(fueraDeHorario("06:00", "09:00"));

        posicion(FUERA, 4.9);
        posicion(FUERA, null);
        assertThat(historial(AlertType.OFF_HOURS)).isEmpty();

        posicion(FUERA, 5d);
        posicion(FUERA, 40d);

        assertThat(historial(AlertType.OFF_HOURS))
                .singleElement()
                .satisfies(
                        a -> {
                            assertThat(a.ruleId()).isEqualTo(regla);
                            assertThat(a.ruleName()).isEqualTo("Antes de las nueve");
                            assertThat(a.severity()).isEqualTo(AlertSeverity.LOW);
                        });
    }

    @Test
    void fueraDeLaFranjaNoAbre() {
        crear(fueraDeHorario("22:00", "05:00"));

        posicion(DENTRO, 40d);

        assertThat(historial(AlertType.OFF_HOURS)).isEmpty();
    }

    @Test
    void fueraDeHorarioCierraTrasDiezMinutosSinMoverse() {
        crear(fueraDeHorario("06:00", "09:00"));
        posicion(FUERA, 30d);

        pasan(Duration.ofMinutes(8));
        posicion(FUERA, 5d);
        pasan(Duration.ofMinutes(9).plusSeconds(59));
        posicion(FUERA, 0d);
        posicion(FUERA, null);
        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);

        pasan(Duration.ofSeconds(1));
        posicion(FUERA, null);
        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);
        posicion(FUERA, 4d);
        assertThat(abiertas(AlertType.OFF_HOURS)).isEmpty();

        posicion(FUERA, 30d);
        assertThat(historial(AlertType.OFF_HOURS)).hasSize(2);
    }

    @Test
    void unaPosicionLentaAtrasadaNoCierraLaDeFueraDeHorario() {
        crear(fueraDeHorario("06:00", "09:00"));
        posicion(FUERA, 30d);
        pasan(Duration.ofMinutes(20));

        deteccion.evaluar(lectura(LUNES_7.plus(Duration.ofMinutes(15)), FUERA, 0d)).block();

        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);
    }

    private void barrer() {
        cierre.barrer().block();
    }

    @Test
    void elBarridoNoTocaLasQueSiguenVigentes() {
        crear(zona("Puerto", geocerca("Puerto"), null, true));
        crear(fueraDeHorario("06:00", "09:00"));
        posicion(DENTRO, 20d);

        barrer();

        assertThat(abiertas(AlertType.ZONE_ENTRY)).hasSize(1);
        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);
    }

    @Test
    void elBarridoCierraAlTerminarElHorarioSinNuevasPosiciones() {
        crear(zona("Puerto", geocerca("Puerto"), lunes("06:00", "09:00"), true));
        crear(fueraDeHorario("06:00", "09:00"));
        pasan(Duration.ofMinutes(119));
        posicion(DENTRO, 20d);
        barrer();
        assertThat(abiertas(AlertType.ZONE_ENTRY)).hasSize(1);
        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);

        pasan(Duration.ofMinutes(1));
        barrer();

        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();
        assertThat(abiertas(AlertType.OFF_HOURS)).isEmpty();
    }

    @Test
    void elBarridoCierraTrasDiezMinutosSinMoverseAunqueNoLleguenPosiciones() {
        crear(fueraDeHorario("06:00", "09:00"));
        posicion(FUERA, 30d);

        pasan(Duration.ofMinutes(10).minusSeconds(1));
        barrer();
        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);

        pasan(Duration.ofSeconds(1));
        barrer();
        assertThat(abiertas(AlertType.OFF_HOURS)).isEmpty();
    }

    @Test
    void sinMarcaEnRedisElBarridoCuentaDesdeLaUltimaRepeticion() {
        crear(fueraDeHorario("06:00", "09:00"));
        posicion(FUERA, 30d);
        pasan(Duration.ofMinutes(5));
        posicion(FUERA, 30d);
        redis.execute(conexion -> conexion.serverCommands().flushAll()).blockLast();

        pasan(Duration.ofMinutes(9));
        barrer();
        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);

        pasan(Duration.ofMinutes(1));
        barrer();
        assertThat(abiertas(AlertType.OFF_HOURS)).isEmpty();
    }

    @Test
    void borrarLaReglaCierraEnElBarridoYElHistorialConservaSuNombre() {
        UUID regla = crear(zona("Puerto", geocerca("Puerto"), null, true));
        posicion(DENTRO, 20d);

        propias.borrar(regla).block();
        barrer();

        assertThat(historial(AlertType.ZONE_ENTRY))
                .singleElement()
                .satisfies(
                        a -> {
                            assertThat(a.status()).isEqualTo(AlertStatus.RESOLVED);
                            assertThat(a.ruleId()).isEqualTo(regla);
                            assertThat(a.ruleName()).isEqualTo("Puerto");
                        });
    }

    @Test
    void apagarLaReglaCierraSoloLaSuya() {
        UUID puerto = geocerca("Puerto");
        UUID regla = crear(zona("Puerto", puerto, null, true));
        crear(zona("Patio", geocerca("Patio"), null, true));
        posicion(DENTRO, 20d);

        propias.editar(regla, zona("Puerto", puerto, null, false), null).block();
        barrer();

        assertThat(abiertas(AlertType.ZONE_ENTRY))
                .extracting(Alert::ruleName)
                .containsExactly("Patio");
    }

    @Test
    void elBarridoCierraCuandoLaReglaDejaDeAplicarleAlVehiculo() {
        crear(zona("Puerto", geocerca("Puerto"), null, true));
        posicion(DENTRO, 20d);

        sql("UPDATE vehicle SET type = 'CAR'");
        pasan(Duration.ofSeconds(11));
        barrer();

        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();
    }

    @Test
    void elBarridoCierraLaDeUnVehiculoDadoDeBaja() {
        crear(zona("Puerto", geocerca("Puerto"), null, true));
        posicion(DENTRO, 20d);

        sql("UPDATE vehicle SET status = 'DECOMMISSIONED'");
        pasan(Duration.ofSeconds(11));
        barrer();

        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();
    }

    @Test
    void desactivarLaGeocercaCierraLaAlertaYNoAbreOtra() {
        crear(zona("Puerto", geocerca("Puerto"), null, true));
        posicion(DENTRO, 20d);

        sql("UPDATE geofence SET active = false");
        barrer();
        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();

        // Pasa la vigencia de la zona recordada.
        pasan(Duration.ofSeconds(11));
        posicion(DENTRO, 20d);
        assertThat(historial(AlertType.ZONE_ENTRY)).hasSize(1);
    }

    private static Instant aLas(String hora) {
        return OffsetDateTime.parse("2026-12-14T" + hora + ":00-05:00").toInstant();
    }

    /**
     * Como en producción con un GPS desfasado: llega una lectura, pasa el barrido, corre el reloj y
     * vuelve a pasar.
     */
    private void llegan(int lecturas, Duration desfase, Duration cadencia) {
        for (int i = 0; i < lecturas; i++) {
            deteccion.evaluar(lectura(AHORA.get().plus(desfase), DENTRO, 30d)).block();
            barrer();
            pasan(cadencia);
            barrer();
        }
    }

    private void unaZonaYFueraDeHorarioDeSeisANueve() {
        crear(zona("Puerto", geocerca("Puerto"), lunes("06:00", "09:00"), true));
        crear(fueraDeHorario("06:00", "09:00"));
    }

    private void unSoloEpisodio() {
        assertThat(historial(AlertType.ZONE_ENTRY)).hasSize(1);
        assertThat(historial(AlertType.OFF_HOURS)).hasSize(1);
        assertThat(abiertas(AlertType.ZONE_ENTRY)).hasSize(1);
        assertThat(abiertas(AlertType.OFF_HOURS)).hasSize(1);
    }

    private void seCierranAlDejarDeLlegar(Duration despues) {
        pasan(despues);
        barrer();
        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();
        assertThat(abiertas(AlertType.OFF_HOURS)).isEmpty();
        assertThat(historial(AlertType.ZONE_ENTRY)).hasSize(1);
        assertThat(historial(AlertType.OFF_HOURS)).hasSize(1);
    }

    @Test
    void unGpsAtrasadoQuinceMinutosNoParteElEpisodio() {
        unaZonaYFueraDeHorarioDeSeisANueve();

        llegan(5, Duration.ofMinutes(-15), Duration.ofMinutes(1));

        unSoloEpisodio();
        AHORA.set(aLas("09:05"));
        barrer();
        assertThat(abiertas(AlertType.ZONE_ENTRY)).isEmpty();
        assertThat(abiertas(AlertType.OFF_HOURS)).isEmpty();
    }

    @Test
    void unGpsAtrasadoDespuesDelFinDeLaFranjaDejaUnaSolaAlertaHastaQueDejaDeLlegar() {
        unaZonaYFueraDeHorarioDeSeisANueve();
        AHORA.set(aLas("09:05"));

        llegan(5, Duration.ofMinutes(-15), Duration.ofSeconds(30));

        unSoloEpisodio();
        seCierranAlDejarDeLlegar(Duration.ofMinutes(2));
    }

    @Test
    void unVolcadoDePosicionesGuardadasDejaUnaSolaAlerta() {
        unaZonaYFueraDeHorarioDeSeisANueve();
        AHORA.set(aLas("10:00"));

        for (int minuto = 0; minuto < 20; minuto++) {
            Instant guardada = aLas("07:00").plus(Duration.ofMinutes(minuto));
            deteccion.evaluar(lectura(guardada, DENTRO, 30d)).block();
            barrer();
            pasan(Duration.ofSeconds(1));
        }

        unSoloEpisodio();
        seCierranAlDejarDeLlegar(Duration.ofMinutes(2));
    }

    @Test
    void unRelojAdelantadoNoAbreAntesDeTiempoNiParpadea() {
        unaZonaYFueraDeHorarioDeSeisANueve();
        AHORA.set(aLas("05:57"));

        llegan(5, Duration.ofMinutes(4), Duration.ofSeconds(30));
        assertThat(historial(AlertType.ZONE_ENTRY)).isEmpty();
        assertThat(historial(AlertType.OFF_HOURS)).isEmpty();

        llegan(6, Duration.ofMinutes(4), Duration.ofSeconds(30));
        unSoloEpisodio();

        AHORA.set(aLas("08:55"));
        sql("DELETE FROM alert");
        llegan(8, Duration.ofMinutes(4), Duration.ofSeconds(30));
        unSoloEpisodio();
        AHORA.set(aLas("09:00"));
        seCierranAlDejarDeLlegar(Duration.ofMinutes(2));
    }
}
