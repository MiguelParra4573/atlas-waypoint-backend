package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PackageCodeInUseException;
import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.PlannedLeg;
import com.promethea.atlas.waypoint.delivery.domain.PlannedRoute;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayAlreadyExistsException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayChangedException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import reactor.test.StepVerifier;

/** Las jornadas contra Postgres real: guardar entera, leer entera y cambiar de estado. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class WorkdayStoreAdapterTests {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 4);

    private static final OffsetDateTime SALIDA = OffsetDateTime.parse("2027-01-04T14:00:00Z");

    @Autowired DatabaseCleaner limpiador;
    @Autowired WorkdayStoreAdapter jornadas;
    @Autowired DistributionCenterRepository centros;
    @Autowired LocationRepository puntos;
    @Autowired DeliveryRepository entregas;
    @Autowired VehicleRepository vehiculos;
    @Autowired DatabaseClient db;

    private UUID vehiculo;
    private UUID otroVehiculo;
    private UUID centro;
    private Location origen;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("JOR001", "TRUCK", 5000)).block().id();
        otroVehiculo = vehiculos.save(VehicleRows.nueva("JOR002", "TRUCK", 5000)).block().id();
        centro =
                centros.save(
                                DistributionCenter.nuevo(
                                        "Norte",
                                        new BigDecimal("-0.100000"),
                                        new BigDecimal("-78.480000"),
                                        null))
                        .block()
                        .id();
        origen =
                puntos.save(
                                Location.nueva(
                                        "Norte",
                                        new BigDecimal("-0.100000"),
                                        new BigDecimal("-78.480000"),
                                        100))
                        .block();
    }

    @Test
    void unaJornadaDe50ParadasVuelveComoSeGuardo() {
        List<WorkdayStop> paradas =
                IntStream.range(0, 50)
                        .mapToObj(
                                i ->
                                        WorkdayStop.nueva(
                                                punto(i),
                                                new PlannedLeg("tramo" + i, SALIDA.plusMinutes(i)),
                                                List.of(paquete(i + "-a"), paquete(i + "-b"))))
                        .toList();
        var ruta = new PlannedRoute("regreso", 42_000, 7_200, SALIDA.plusHours(6));

        Workday guardada = jornadas.crear(jornada(vehiculo, LUNES, ruta, paradas)).block();
        Workday leida = jornadas.buscarPorId(guardada.id()).block();

        assertThat(leida).isEqualTo(guardada);
        assertThat(leida)
                .usingRecursiveComparison()
                .withComparatorForType(OffsetDateTime.timeLineOrder(), OffsetDateTime.class)
                .ignoringFields("id", "stops.id", "stops.location.id", "stops.packages.deliveryId")
                .isEqualTo(jornada(vehiculo, LUNES, ruta, paradas));
        assertThat(leida.stops())
                .allSatisfy(
                        parada -> {
                            assertThat(parada.id()).isNotNull();
                            assertThat(parada.location().id()).isNotNull();
                            assertThat(parada.packages())
                                    .extracting(WorkdayPackage::deliveryId)
                                    .doesNotContainNull();
                        });
        assertThat(entregas.findById(leida.stops().get(7).packages().get(0).deliveryId()).block())
                .satisfies(
                        fila -> {
                            assertThat(fila.packageCode()).isEqualTo("7-a");
                            assertThat(fila.vehicleId()).isNull();
                            assertThat(fila.originLocationId()).isEqualTo(origen.id());
                            assertThat(fila.destinationLocationId())
                                    .isEqualTo(leida.stops().get(7).location().id());
                        });
    }

    @Test
    void sinTrazoTambienSeGuarda() {
        Workday guardada = jornadas.crear(jornada(vehiculo, LUNES, "P1")).block();

        assertThat(guardada.route()).isNull();
        assertThat(guardada.stops()).singleElement().extracting(WorkdayStop::leg).isNull();
    }

    @Test
    void dosALaVezParaElMismoVehiculoYDiaSoloGanaUna() {
        List<Signal<Workday>> resultados =
                aLaVez(
                        jornadas.crear(jornada(vehiculo, LUNES, "P1")),
                        jornadas.crear(jornada(vehiculo, LUNES, "P2")));

        assertThat(resultados).filteredOn(Signal::isOnNext).hasSize(1);
        assertThat(resultados)
                .filteredOn(Signal::isOnError)
                .singleElement()
                .satisfies(
                        s ->
                                assertThat(s.getThrowable())
                                        .isInstanceOf(WorkdayAlreadyExistsException.class));
        assertThat(contar("workday")).isEqualTo(1);
        assertThat(contar("delivery")).isEqualTo(1);
    }

    @Test
    void unaCanceladaDejaLibreElDiaDelVehiculo() {
        Workday guardada = jornadas.crear(jornada(vehiculo, LUNES, "P1")).block();
        jornadas.transicionar(guardada.cancelada(), WorkdayStatus.DRAFT).block();

        StepVerifier.create(jornadas.crear(jornada(vehiculo, LUNES, "P2")))
                .expectNextCount(1)
                .verifyComplete();
    }

    @Test
    void dosALaVezConElMismoCodigoSoloGanaUnaYLaOtraNoDejaNada() {
        List<Signal<Workday>> resultados =
                aLaVez(
                        jornadas.crear(jornada(vehiculo, LUNES, "P1")),
                        jornadas.crear(jornada(otroVehiculo, LUNES, "P1")));

        assertThat(resultados).filteredOn(Signal::isOnNext).hasSize(1);
        assertThat(resultados)
                .filteredOn(Signal::isOnError)
                .singleElement()
                .satisfies(
                        s ->
                                assertThat(s.getThrowable())
                                        .isInstanceOf(PackageCodeInUseException.class)
                                        .hasMessage("Ya hay un paquete con el código P1."));
        assertThat(contar("workday")).isEqualTo(1);
        assertThat(contar("workday_stop")).isEqualTo(1);
        assertThat(contar("location")).as("el centro y una parada").isEqualTo(2);
    }

    @Test
    void soloSeReintentaLoQueNoSeEntrego() {
        jornadas.crear(jornada(vehiculo, LUNES, "P1")).block();
        Workday reintento = jornada(vehiculo, LUNES.plusDays(1), intento("P1", 2));

        StepVerifier.create(jornadas.crear(reintento))
                .expectError(PackageCodeInUseException.class)
                .verify();
        marcar(DeliveryStatus.DELIVERED, null);
        StepVerifier.create(jornadas.crear(reintento))
                .expectError(PackageCodeInUseException.class)
                .verify();
        marcar(DeliveryStatus.NOT_DELIVERED, FailureReason.RECIPIENT_ABSENT);
        StepVerifier.create(jornadas.crear(jornada(vehiculo, LUNES.plusDays(1), "P1")))
                .as("el intento 1 ya existe")
                .expectError(PackageCodeInUseException.class)
                .verify();
        StepVerifier.create(jornadas.crear(reintento)).expectNextCount(1).verifyComplete();
    }

    @Test
    void guardarElPlanBorraLoQueLaJornadaYaNoTrae() {
        Location reutilizable =
                puntos.save(
                                Location.nueva(
                                        "Tienda",
                                        new BigDecimal("-0.300000"),
                                        new BigDecimal("-78.500000"),
                                        100))
                        .block();
        Workday antes =
                jornadas.crear(
                                jornada(
                                        vehiculo,
                                        LUNES,
                                        null,
                                        List.of(
                                                WorkdayStop.nueva(
                                                        reutilizable, null, List.of(paquete("P1"))),
                                                WorkdayStop.nueva(
                                                        punto(1), null, List.of(paquete("P2"))),
                                                WorkdayStop.nueva(
                                                        punto(2),
                                                        null,
                                                        List.of(paquete("P3"), paquete("P4"))))))
                        .block();
        Workday otra = jornadas.crear(jornada(otroVehiculo, LUNES, "P5")).block();
        Workday recortada = antes;
        for (String codigo : List.of("P1", "P2", "P3")) {
            recortada = recortada.sinPaquete(idDe(antes, codigo));
        }

        Workday despues = jornadas.guardarPlan(recortada).block();

        assertThat(despues.version()).isEqualTo(1);
        assertThat(despues.stops())
                .singleElement()
                .satisfies(
                        parada -> {
                            assertThat(parada.id()).isEqualTo(antes.stops().get(2).id());
                            assertThat(parada.packages())
                                    .extracting(WorkdayPackage::code)
                                    .containsExactly("P4");
                        });
        assertThat(puntos.existsById(reutilizable.id()).block()).isTrue();
        assertThat(puntos.existsById(antes.stops().get(1).location().id()).block()).isFalse();
        assertThat(jornadas.buscarPorId(otra.id()).block()).isEqualTo(otra);

        StepVerifier.create(jornadas.guardarPlan(antes))
                .expectError(WorkdayChangedException.class)
                .verify();
        assertThat(jornadas.buscarPorId(antes.id()).block()).isEqualTo(despues);
    }

    private static UUID idDe(Workday jornada, String codigo) {
        return jornada.stops().stream()
                .flatMap(parada -> parada.packages().stream())
                .filter(paquete -> paquete.code().equals(codigo))
                .map(WorkdayPackage::deliveryId)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void transicionarGuardaElEstadoYSubeLaVersion() {
        Workday borrador = jornadas.crear(jornada(vehiculo, LUNES, "P1")).block();

        assertThat(jornadas.transicionar(borrador.confirmada(), WorkdayStatus.DRAFT).block())
                .isTrue();
        Workday confirmada = jornadas.buscarPorId(borrador.id()).block();
        assertThat(confirmada.version()).isEqualTo(borrador.version() + 1);
        jornadas.transicionar(confirmada.iniciada(SALIDA, true), WorkdayStatus.CONFIRMED).block();
        Workday enCurso = jornadas.buscarPorId(borrador.id()).block();
        jornadas.transicionar(enCurso.cerrada(SALIDA.plusHours(5)), WorkdayStatus.IN_PROGRESS)
                .block();

        Workday cerrada = jornadas.buscarPorId(borrador.id()).block();
        assertThat(cerrada.status()).isEqualTo(WorkdayStatus.CLOSED);
        assertThat(cerrada.departedAt()).isEqualTo(SALIDA);
        assertThat(cerrada.departureEstimated()).isTrue();
        assertThat(cerrada.closedAt()).isEqualTo(SALIDA.plusHours(5));
    }

    /** Confirmar y reabrir deja el mismo estado, pero no la misma versión. */
    @Test
    void conUnaVersionViejaNoEscribe() {
        Workday vieja = jornadas.crear(jornada(vehiculo, LUNES, "P1")).block();
        jornadas.transicionar(vieja.confirmada(), WorkdayStatus.DRAFT).block();
        Workday confirmada = jornadas.buscarPorId(vieja.id()).block();
        jornadas.transicionar(confirmada.reabierta(), WorkdayStatus.CONFIRMED).block();

        assertThat(jornadas.transicionar(vieja.cancelada(), WorkdayStatus.DRAFT).block()).isFalse();
        assertThat(jornadas.buscarPorId(vieja.id()).block().status())
                .isEqualTo(WorkdayStatus.DRAFT);
    }

    @Test
    void dosTransicionesALaVezSoloUnaGana() {
        Workday borrador = jornadas.crear(jornada(vehiculo, LUNES, "P1")).block();

        List<Boolean> resultados =
                Flux.merge(
                                jornadas.transicionar(borrador.confirmada(), WorkdayStatus.DRAFT),
                                jornadas.transicionar(borrador.cancelada(), WorkdayStatus.DRAFT))
                        .collectList()
                        .block();

        assertThat(resultados).containsExactlyInAnyOrder(true, false);
    }

    private static List<Signal<Workday>> aLaVez(Mono<Workday> una, Mono<Workday> otra) {
        return Flux.merge(una.materialize(), otra.materialize())
                .filter(s -> s.isOnNext() || s.isOnError())
                .collectList()
                .block();
    }

    private Long contar(String tabla) {
        return db.sql("SELECT count(*) FROM " + tabla).mapValue(Long.class).one().block();
    }

    private void marcar(DeliveryStatus estado, FailureReason motivo) {
        db.sql(
                        "UPDATE delivery SET status = '"
                                + estado
                                + "', failure_reason = "
                                + (motivo == null ? "NULL" : "'" + motivo + "'"))
                .then()
                .block();
    }

    private Workday jornada(UUID deVehiculo, LocalDate fecha, String codigo) {
        return jornada(deVehiculo, fecha, intento(codigo, 1));
    }

    private Workday jornada(UUID deVehiculo, LocalDate fecha, WorkdayPackage paquete) {
        return jornada(
                deVehiculo,
                fecha,
                null,
                List.of(WorkdayStop.nueva(punto(1), null, List.of(paquete))));
    }

    private Workday jornada(
            UUID deVehiculo, LocalDate fecha, PlannedRoute ruta, List<WorkdayStop> paradas) {
        return Workday.nueva(
                deVehiculo,
                fecha,
                centro,
                origen,
                new PlannedHours(SALIDA, SALIDA.plusHours(8), 5, 30),
                ruta,
                paradas);
    }

    private static Location punto(int i) {
        return Location.dePaquete(
                "Calle " + i,
                new BigDecimal("-0.200000").subtract(BigDecimal.valueOf(i, 3)).setScale(6),
                new BigDecimal("-78.500000"),
                80);
    }

    private static WorkdayPackage paquete(String codigo) {
        return intento(codigo, 1);
    }

    private static WorkdayPackage intento(String codigo, int intento) {
        return WorkdayPackage.nuevo(codigo, intento, "Ana", 20, SALIDA, SALIDA.plusHours(8));
    }
}
