package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta.Motivo;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.Tramo;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

class PlanificadorDeJornadasTests {

    private static final OffsetDateTime SALIDA = OffsetDateTime.parse("2027-01-04T09:00-05:00");

    private final AtomicInteger llamadas = new AtomicInteger();
    private final AtomicInteger aLaVez = new AtomicInteger();
    private final AtomicInteger maximo = new AtomicInteger();

    /** Cada respuesta tarda 20 ms; con {@code motivo}, todas las tablas fallan. */
    private PlanificadorDeJornadas planificador(@Nullable Motivo motivo) {
        return new PlanificadorDeJornadas(
                new RutaService(
                        new MotorDeRutas() {
                            @Override
                            public Mono<double[][]> tiempos(List<Coordenada> puntos) {
                                return responder(new double[puntos.size()][puntos.size()], motivo);
                            }

                            @Override
                            public Mono<List<Tramo>> trazar(List<Coordenada> recorrido) {
                                int tramos = recorrido.size() - 1;
                                return responder(
                                        Collections.nCopies(tramos, new Tramo("t", 10, 60)), null);
                            }
                        }));
    }

    private <T> Mono<T> responder(T respuesta, @Nullable Motivo motivo) {
        return Mono.defer(
                () -> {
                    llamadas.incrementAndGet();
                    maximo.accumulateAndGet(aLaVez.incrementAndGet(), Math::max);
                    return Mono.delay(Duration.ofMillis(20))
                            .doOnNext(t -> aLaVez.decrementAndGet())
                            .flatMap(
                                    t ->
                                            motivo == null
                                                    ? Mono.just(respuesta)
                                                    : Mono.error(
                                                            new MotorDeRutasException(motivo)));
                });
    }

    private static List<Workday> jornadas(int cuantas) {
        return IntStream.range(0, cuantas).mapToObj(i -> jornada()).toList();
    }

    private static Workday jornada() {
        return Workday.nueva(
                        UUID.randomUUID(),
                        LocalDate.of(2027, 1, 4),
                        UUID.randomUUID(),
                        punto("-0.1"),
                        new PlannedHours(SALIDA, SALIDA.plusHours(8), 5, 0),
                        null,
                        List.of())
                .conPaquete(punto("-0.2"), paquete("1"))
                .conPaquete(punto("-0.3"), paquete("2"));
    }

    private static Location punto(String lat) {
        return Location.dePaquete(lat, new BigDecimal(lat), new BigDecimal("-78.5"), 100);
    }

    private static WorkdayPackage paquete(String codigo) {
        return WorkdayPackage.nuevo(codigo, 1, "Ana", 1, SALIDA, SALIDA.plusHours(8));
    }

    private static List<Workday> planificar(PlanificadorDeJornadas con, List<Workday> jornadas) {
        return con.planificar(jornadas).collectList().block(Duration.ofSeconds(20));
    }

    @Test
    void trazaTodasEnSuOrdenConCuatroConsultasALaVezComoMucho() {
        List<Workday> jornadas = jornadas(20);

        List<Workday> planificadas = planificar(planificador(null), jornadas);

        assertThat(planificadas)
                .extracting(Workday::vehicleId)
                .containsExactlyElementsOf(jornadas.stream().map(Workday::vehicleId).toList());
        assertThat(planificadas).allMatch(jornada -> jornada.route() != null);
        assertThat(maximo.get()).isLessThanOrEqualTo(4);
    }

    @Test
    void conElMotorCaidoNoInsisteConLasDemas() {
        List<Workday> jornadas = jornadas(40);

        List<Workday> planificadas = planificar(planificador(Motivo.MOTOR_NO_DISPONIBLE), jornadas);

        assertThat(planificadas).containsExactlyElementsOf(jornadas);
        assertThat(llamadas.get()).isLessThanOrEqualTo(4);
    }

    @Test
    void unPuntoSinCalleNoAfectaALasDemas() {
        planificar(planificador(Motivo.PUNTO_SIN_CALLE), jornadas(10));

        assertThat(llamadas.get()).isEqualTo(10);
    }

    @Test
    void laQueYaTieneTrazoNoSeVuelveACalcular() {
        List<Workday> trazadas = planificar(planificador(null), jornadas(1));
        llamadas.set(0);

        assertThat(planificar(planificador(null), trazadas)).isEqualTo(trazadas);
        assertThat(llamadas.get()).isZero();
    }
}
