package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Las paradas, el trazo y las horas previstas de una jornada en borrador. */
class PlanDeWorkdayTests {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 4);

    private static OffsetDateTime a(String hora) {
        return OffsetDateTime.parse("2027-01-04T" + hora + "-05:00");
    }

    private static WorkSchedule horario(LocalTime salida, @Nullable Integer pausa) {
        return new WorkSchedule(
                null,
                List.of(new WorkSchedule.Day(DayOfWeek.MONDAY, LocalTime.of(8, 0), salida)),
                60,
                60,
                pausa,
                120,
                5);
    }

    private static Location punto(String nombre, String lat) {
        return Location.dePaquete(nombre, new BigDecimal(lat), new BigDecimal("-78.500000"), 100);
    }

    private static WorkdayPackage paquete(String codigo) {
        return WorkdayPackage.nuevo(codigo, 1, "Ana", 20, a("08:00"), a("18:00"));
    }

    private static Workday vacia(PlannedHours horas) {
        return Workday.nueva(
                UUID.randomUUID(),
                LUNES,
                UUID.randomUUID(),
                punto("Centro", "-0.100000"),
                horas,
                null,
                List.of());
    }

    private static Workday conDosParadas(@Nullable Integer pausa) {
        return vacia(PlannedHours.de(horario(LocalTime.of(18, 0), pausa), LUNES))
                .conPaquete(punto("A", "-0.200000"), paquete("1"))
                .conPaquete(punto("B", "-0.300000"), paquete("2"));
    }

    private static Trazado trazado(int ida, int entre, int regreso) {
        return new Trazado(
                List.of(new Tramo("ida", 1000, ida), new Tramo("entre", 2000, entre)),
                new Tramo("vuelta", 3000, regreso),
                null);
    }

    /** Criterio 3 de P23. */
    @Test
    void tresPaquetesEnLaMismaUbicacionSonUnaParada() {
        Workday jornada =
                conDosParadas(null)
                        .conPaquete(punto("A otra vez", "-0.2"), paquete("3"))
                        .conPaquete(punto("A", "-0.200000"), paquete("4"));

        assertThat(jornada.stops()).hasSize(2);
        assertThat(jornada.stops().get(0).packages())
                .extracting(WorkdayPackage::code)
                .containsExactly("1", "3", "4");
        assertThat(jornada.stops().get(0).location().name()).isEqualTo("A");
        assertThat(jornada.totalKg()).isEqualTo(80);
    }

    @Test
    void lasHorasSumanManejoYAtencionDeLasAnteriores() {
        Workday jornada = conDosParadas(null).conTrazo(trazado(600, 1200, 1800));

        assertThat(jornada.stops())
                .extracting(parada -> parada.leg().plannedArrivalAt())
                .containsExactly(a("09:10"), a("09:35"));
        assertThat(jornada.route().plannedReturnAt()).isEqualTo(a("10:10"));
        assertThat(jornada.route().durationS()).isEqualTo(70 * 60);
        assertThat(jornada.route().distanceM()).isEqualTo(6000);
        assertThat(jornada.overtimeMinutes()).isZero();
    }

    @Test
    void laPausaRetrasaElRegresoPeroNoLasLlegadas() {
        Workday jornada = conDosParadas(30).conTrazo(trazado(600, 1200, 1800));

        assertThat(jornada.stops().get(1).leg().plannedArrivalAt()).isEqualTo(a("09:35"));
        assertThat(jornada.route().plannedReturnAt()).isEqualTo(a("10:40"));
        assertThat(jornada.route().durationS()).isEqualTo(100 * 60);
    }

    /** Criterio 10 de P23: de 8:00 a 18:00, con una hora de carga y una de cierre. */
    @Test
    void unaRutaQueTerminaALas1720SePasa20Minutos() {
        // De 9:00 a 17:20 hay 500 minutos: 10 de atención y 490 de manejo.
        Workday jornada = conDosParadas(null).conTrazo(trazado(160 * 60, 160 * 60, 170 * 60));

        assertThat(jornada.hours().departureAt()).isEqualTo(a("09:00"));
        assertThat(jornada.hours().returnLimitAt()).isEqualTo(a("17:00"));
        assertThat(jornada.route().plannedReturnAt()).isEqualTo(a("17:20"));
        assertThat(jornada.overtimeMinutes()).isEqualTo(20);
        assertThat(PlannedHours.de(horario(LocalTime.of(17, 30), null), LUNES).returnLimitAt())
                .isEqualTo(a("16:30"));
    }

    @Test
    void unMinutoEmpezadoCuentaYElLimiteJustoCabe() {
        PlannedHours horas = conDosParadas(null).hours();

        assertThat(horas.minutosDeExceso(a("17:00"))).isZero();
        assertThat(horas.minutosDeExceso(a("17:00").plusSeconds(1))).isEqualTo(1);
        assertThat(horas.minutosDeExceso(a("17:01"))).isEqualTo(1);
    }

    @Test
    void unaParadaNuevaQuitaElTrazoYUnPaqueteEnUnaQueYaEstabaLoConserva() {
        Workday trazada = conDosParadas(null).conTrazo(trazado(1, 1, 1));

        Workday misma = trazada.conPaquete(punto("A", "-0.200000"), paquete("3"));
        Workday otra = trazada.conPaquete(punto("C", "-0.400000"), paquete("3"));

        assertThat(misma.route()).isEqualTo(trazada.route());
        assertThat(otra.route()).isNull();
        assertThat(otra.stops()).hasSize(3).allMatch(parada -> parada.leg() == null);
    }

    @Test
    void quitarElUltimoPaqueteDeUnaParadaQuitaLaParadaYElTrazo() {
        Workday trazada = guardada(conDosParadas(null)).conTrazo(trazado(1, 1, 1));
        UUID primero = trazada.stops().get(0).packages().get(0).deliveryId();

        Workday sinPrimera = trazada.sinPaquete(primero);

        assertThat(sinPrimera.stops()).singleElement().matches(p -> p.leg() == null);
        assertThat(sinPrimera.route()).isNull();
        UUID unico = sinPrimera.stops().get(0).packages().get(0).deliveryId();
        assertThatThrownBy(() -> sinPrimera.sinPaquete(unico))
                .isInstanceOf(LastPackageException.class);
        assertThatThrownBy(() -> sinPrimera.sinPaquete(primero))
                .isInstanceOf(PackageNotInWorkdayException.class);
    }

    @Test
    void reordenarQuitaElTrazoSalvoQueSeaElMismoOrden() {
        Workday trazada = guardada(conDosParadas(null)).conTrazo(trazado(1, 1, 1));
        UUID a = trazada.stops().get(0).id();
        UUID b = trazada.stops().get(1).id();

        assertThat(trazada.enOrden(List.of(a, b))).isSameAs(trazada);
        Workday alReves = trazada.enOrden(List.of(b, a));
        assertThat(alReves.stops()).extracting(WorkdayStop::id).containsExactly(b, a);
        assertThat(alReves.route()).isNull();
        for (List<UUID> malo : List.of(List.of(a), List.of(a, a), List.of(a, b, a))) {
            assertThatThrownBy(() -> trazada.enOrden(malo))
                    .isInstanceOf(InvalidStopOrderException.class);
        }
    }

    /** Con los id que da la base. */
    private static Workday guardada(Workday jornada) {
        return jornada.conParadas(
                jornada.stops().stream()
                        .map(
                                parada ->
                                        new WorkdayStop(
                                                UUID.randomUUID(),
                                                parada.location(),
                                                null,
                                                null,
                                                null,
                                                parada.packages().stream()
                                                        .map(PlanDeWorkdayTests::conId)
                                                        .toList()))
                        .toList());
    }

    private static WorkdayPackage conId(WorkdayPackage p) {
        return new WorkdayPackage(
                UUID.randomUUID(),
                p.code(),
                p.attempt(),
                p.recipient(),
                p.cargoKg(),
                p.windowStart(),
                p.windowEnd(),
                p.status(),
                p.failureReason(),
                p.loaded());
    }

    /** Cada motivo, en el orden en que se dicen. */
    @Test
    void loQueImpideConfirmar() {
        Workday sinTrazo = conDosParadas(null);
        Workday trazada = sinTrazo.conTrazo(trazado(1, 1, 30_000));
        int kilos = trazada.totalKg();

        trazada.exigirConfirmable(LUNES, true, kilos);
        trazada.exigirConfirmable(LUNES.minusDays(7), true, null);
        assertThat(trazada.overtimeMinutes()).as("pasarse de hora no impide").isPositive();
        noConfirma(trazada, LUNES.plusDays(1), false, 1, "La fecha de la ruta ya pasó");
        noConfirma(trazada.conParadas(List.of()), LUNES, false, 1, "no tiene paquetes");
        noConfirma(trazada, LUNES, false, 1, "no está operativo");
        noConfirma(sinTrazo, LUNES, true, kilos - 7, "supera en 7 kg");
        noConfirma(sinTrazo, LUNES, true, kilos, "Falta el recorrido");
    }

    private static void noConfirma(
            Workday jornada, LocalDate hoy, boolean operativo, int capacidad, String motivo) {
        assertThatThrownBy(() -> jornada.exigirConfirmable(hoy, operativo, capacidad))
                .isInstanceOf(WorkdayNotConfirmableException.class)
                .hasMessageContaining(motivo);
    }

    @Test
    void cambiaDeVehiculoSoloAntesDeSalirYSiCabe() {
        Workday confirmada = conDosParadas(null).confirmada();
        UUID otro = UUID.randomUUID();

        Workday movida = confirmada.enVehiculo(otro, true, null);
        assertThat(movida.vehicleId()).isEqualTo(otro);
        assertThat(movida.status()).isEqualTo(WorkdayStatus.CONFIRMED);
        assertThatThrownBy(() -> confirmada.enVehiculo(otro, false, null))
                .isInstanceOf(InvalidWorkdayVehicleException.class);
        assertThatThrownBy(() -> confirmada.enVehiculo(otro, true, 1))
                .isInstanceOf(InvalidWorkdayVehicleException.class);
        Workday enCurso = confirmada.iniciada(a("09:00"), false);
        assertThatThrownBy(() -> enCurso.enVehiculo(otro, true, null))
                .isInstanceOf(WorkdayVehicleNotChangeableException.class);
    }

    @Test
    void sinTrazadoQuedaSinRutaYSinExceso() {
        Workday jornada =
                conDosParadas(null)
                        .conTrazo(
                                Trazado.sinTrazo(
                                        new FalloDeRuta(
                                                FalloDeRuta.Motivo.SIN_RUTA, false, List.of())));

        assertThat(jornada.route()).isNull();
        assertThat(jornada.overtimeMinutes()).isZero();
    }

    @Test
    void fueraDeBorradorElPlanNoCambia() {
        Workday confirmada = conDosParadas(null).confirmada();

        assertThatThrownBy(() -> confirmada.conParadas(confirmada.stops()))
                .isInstanceOf(WorkdayNotEditableException.class);
        assertThatThrownBy(() -> confirmada.conTrazo(trazado(1, 1, 1)))
                .isInstanceOf(WorkdayNotEditableException.class);
    }
}
