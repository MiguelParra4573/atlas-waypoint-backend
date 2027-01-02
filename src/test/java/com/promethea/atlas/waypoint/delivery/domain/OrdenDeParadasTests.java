package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class OrdenDeParadasTests {

    @Test
    void sin_paradas_o_con_una_no_hay_nada_que_ordenar() {
        assertThat(OrdenDeParadas.sugerir(new double[][] {{0}})).isEmpty();
        assertThat(OrdenDeParadas.sugerir(new double[][] {{0, 5}, {7, 0}})).containsExactly(0);
    }

    @Test
    void con_dos_paradas_manda_el_sentido_mas_barato() {
        // Centro -> 1 -> 2 -> centro cuesta 30; al revés, 3.
        double[][] costos = {{0, 10, 1}, {1, 0, 10}, {10, 1, 0}};

        assertThat(OrdenDeParadas.sugerir(costos)).containsExactly(1, 0);
    }

    @Test
    void las_paradas_en_el_mismo_punto_quedan_seguidas() {
        double[][] costos = matriz(new double[][] {{0, 0}, {1, 0}, {9, 0}, {1, 0}, {5, 0}});

        List<Integer> orden = OrdenDeParadas.sugerir(costos);

        assertThat(orden).containsExactlyInAnyOrder(0, 1, 2, 3);
        assertThat(Math.abs(orden.indexOf(0) - orden.indexOf(2))).isEqualTo(1);
    }

    @Test
    void todas_en_el_mismo_punto_que_el_centro_conservan_el_orden() {
        assertThat(OrdenDeParadas.sugerir(new double[5][5])).containsExactly(0, 1, 2, 3);
    }

    /**
     * Contra la fuerza bruta, con hasta 8 paradas y costos asimétricos: ningún caso se aleja más de
     * un 15 % del óptimo y el promedio queda a menos de un 2 %.
     */
    @Test
    void queda_cerca_del_optimo_por_fuerza_bruta() {
        Random azar = new Random(23);
        int casos = 600;
        double suma = 0;
        double peor = 1;
        int optimos = 0;
        for (int caso = 0; caso < casos; caso++) {
            double[][] costos = aleatoria(azar, 3 + caso % 6);
            double propuesto = costo(costos, OrdenDeParadas.sugerir(costos));
            double razon = propuesto / optimo(costos, new ArrayList<>(), 0, 0);
            suma += razon;
            peor = Math.max(peor, razon);
            if (razon < 1.000001) {
                optimos++;
            }
        }
        System.out.printf(
                "orden: %d casos, %d optimos, razon media %.4f, peor %.4f%n",
                casos, optimos, suma / casos, peor);

        assertThat(peor).isLessThan(1.15);
        assertThat(suma / casos).isLessThan(1.02);
    }

    @Test
    void la_misma_matriz_da_siempre_el_mismo_orden() {
        double[][] costos = aleatoria(new Random(7), 30);

        assertThat(OrdenDeParadas.sugerir(costos)).isEqualTo(OrdenDeParadas.sugerir(costos));
    }

    @Test
    void cincuenta_paradas_se_ordenan_en_menos_de_dos_segundos() {
        double[][] costos = aleatoria(new Random(50), 50);
        long inicio = System.nanoTime();

        List<Integer> orden = OrdenDeParadas.sugerir(costos);

        Duration tardo = Duration.ofNanos(System.nanoTime() - inicio);
        System.out.println("orden: 50 paradas en " + tardo.toMillis() + " ms");
        assertThat(orden)
                .containsExactlyInAnyOrderElementsOf(IntStream.range(0, 50).boxed().toList());
        assertThat(tardo).isLessThan(Duration.ofSeconds(2));
    }

    /** Puntos en un plano; cada sentido se alarga hasta un 40 %, como las calles de una vía. */
    private static double[][] aleatoria(Random azar, int paradas) {
        double[][] puntos = new double[paradas + 1][2];
        for (double[] punto : puntos) {
            punto[0] = azar.nextDouble() * 1_000;
            punto[1] = azar.nextDouble() * 1_000;
        }
        double[][] costos = matriz(puntos);
        for (double[] fila : costos) {
            for (int j = 0; j < fila.length; j++) {
                fila[j] *= 1 + azar.nextDouble() * 0.4;
            }
        }
        return costos;
    }

    private static double[][] matriz(double[][] puntos) {
        double[][] costos = new double[puntos.length][puntos.length];
        for (int i = 0; i < puntos.length; i++) {
            for (int j = 0; j < puntos.length; j++) {
                costos[i][j] = Math.hypot(puntos[i][0] - puntos[j][0], puntos[i][1] - puntos[j][1]);
            }
        }
        return costos;
    }

    private static double costo(double[][] costos, List<Integer> orden) {
        double total = 0;
        int actual = 0;
        for (int parada : orden) {
            total += costos[actual][parada + 1];
            actual = parada + 1;
        }
        return total + costos[actual][0];
    }

    private static double optimo(
            double[][] costos, List<Integer> visitadas, int actual, double acumulado) {
        if (visitadas.size() == costos.length - 1) {
            return acumulado + costos[actual][0];
        }
        double mejor = Double.MAX_VALUE;
        for (int punto = 1; punto < costos.length; punto++) {
            if (!visitadas.contains(punto)) {
                visitadas.add(punto);
                mejor =
                        Math.min(
                                mejor,
                                optimo(
                                        costos,
                                        visitadas,
                                        punto,
                                        acumulado + costos[actual][punto]));
                visitadas.remove(visitadas.size() - 1);
            }
        }
        return mejor;
    }
}
