package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta.Motivo;
import com.promethea.atlas.waypoint.delivery.domain.OrdenSugerido;
import com.promethea.atlas.waypoint.delivery.domain.Tramo;
import com.promethea.atlas.waypoint.delivery.domain.Trazado;
import java.util.List;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class RutaServiceTests {

    private static final Coordenada CENTRO = new Coordenada(-0.18, -78.48);
    private static final Coordenada A = new Coordenada(-0.19, -78.49);
    private static final Coordenada B = new Coordenada(-0.20, -78.50);

    @Test
    void ordena_con_los_tiempos_del_motor() {
        double[][] tiempos = {{0, 10, 1}, {1, 0, 10}, {10, 1, 0}};
        var rutas = new RutaService(motor(Mono.just(tiempos), Mono.never()));

        StepVerifier.create(rutas.sugerirOrden(CENTRO, List.of(A, B)))
                .expectNext(new OrdenSugerido(List.of(1, 0), null))
                .verifyComplete();
    }

    @Test
    void sin_motor_conserva_el_orden_recibido_y_lo_dice() {
        var rutas =
                new RutaService(
                        motor(
                                Mono.error(new MotorDeRutasException(Motivo.MOTOR_NO_DISPONIBLE)),
                                Mono.never()));

        StepVerifier.create(rutas.sugerirOrden(CENTRO, List.of(B, A)))
                .expectNext(
                        new OrdenSugerido(
                                List.of(0, 1),
                                new FalloDeRuta(Motivo.MOTOR_NO_DISPONIBLE, false, List.of())))
                .verifyComplete();
    }

    @Test
    void con_cero_o_una_parada_no_consulta_al_motor() {
        var rutas = new RutaService(motor(Mono.never(), Mono.never()));

        StepVerifier.create(rutas.sugerirOrden(CENTRO, List.of()))
                .expectNext(new OrdenSugerido(List.of(), null))
                .verifyComplete();
        StepVerifier.create(rutas.sugerirOrden(CENTRO, List.of(A)))
                .expectNext(new OrdenSugerido(List.of(0), null))
                .verifyComplete();
        StepVerifier.create(rutas.trazar(CENTRO, List.of()))
                .expectNext(new Trazado(List.of(), null, null))
                .verifyComplete();
    }

    @Test
    void el_trazo_separa_los_tramos_a_las_paradas_del_regreso() {
        Tramo ida = new Tramo("a", 100, 10);
        Tramo entre = new Tramo("b", 200, 20);
        Tramo vuelta = new Tramo("c", 300, 30);
        var rutas = new RutaService(motor(Mono.never(), Mono.just(List.of(ida, entre, vuelta))));

        StepVerifier.create(rutas.trazar(CENTRO, List.of(A, B)))
                .assertNext(
                        trazado -> {
                            assertThat(trazado.aParadas()).containsExactly(ida, entre);
                            assertThat(trazado.regreso()).isEqualTo(vuelta);
                            assertThat(trazado.metros()).isEqualTo(600);
                            assertThat(trazado.segundos()).isEqualTo(60);
                            assertThat(trazado.fallo()).isNull();
                        })
                .verifyComplete();
    }

    /** El motor recibe centro, A, B, centro: sus posiciones se traducen a las de las paradas. */
    @Test
    void el_fallo_del_trazo_nombra_las_paradas_y_el_centro() {
        var rutas =
                new RutaService(
                        motor(
                                Mono.never(),
                                Mono.error(
                                        new MotorDeRutasException(
                                                Motivo.PUNTO_SIN_CALLE, List.of(0, 2, 3)))));

        StepVerifier.create(rutas.trazar(CENTRO, List.of(A, B)))
                .expectNext(
                        Trazado.sinTrazo(new FalloDeRuta(Motivo.PUNTO_SIN_CALLE, true, List.of(1))))
                .verifyComplete();
    }

    private static MotorDeRutas motor(Mono<double[][]> tiempos, Mono<List<Tramo>> tramos) {
        return new MotorDeRutas() {
            @Override
            public Mono<double[][]> tiempos(List<Coordenada> puntos) {
                return tiempos;
            }

            @Override
            public Mono<List<Tramo>> trazar(List<Coordenada> recorrido) {
                return tramos;
            }
        };
    }
}
