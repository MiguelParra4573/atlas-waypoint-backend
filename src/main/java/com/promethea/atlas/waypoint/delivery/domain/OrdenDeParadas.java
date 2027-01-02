package com.promethea.atlas.waypoint.delivery.domain;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Orden corto de visita de las paradas, saliendo del centro y volviendo a él (P23). Parte del
 * vecino más cercano y lo mejora moviendo bloques de hasta tres paradas (or-opt) e invirtiendo
 * segmentos (2-opt). Los costos pueden ser asimétricos: ir no cuesta lo mismo que volver. Es
 * determinista y no garantiza el óptimo.
 */
public final class OrdenDeParadas {

    /** Tope de mejoras aceptadas, para acotar el tiempo de cálculo. */
    private static final int MAX_MEJORAS = 1_000;

    /** Una mejora menor que esto es ruido de redondeo. */
    private static final double MEJORA_MINIMA = 1e-6;

    private static final int BLOQUE_MAXIMO = 3;

    private OrdenDeParadas() {}

    /**
     * Las posiciones de las paradas, de 0 en adelante, en el orden de visita.
     *
     * @param costos matriz cuadrada de costos entre puntos; el 0 es el centro y el {@code i} la
     *     parada {@code i - 1}
     */
    public static List<Integer> sugerir(double[][] costos) {
        int[] recorrido = vecinoMasCercano(costos);
        double costo = costo(costos, recorrido);
        for (int mejoras = 0; mejoras < MAX_MEJORAS; mejoras++) {
            int[] mejor = primeraMejora(costos, recorrido, costo);
            if (mejor.length == 0) {
                break;
            }
            recorrido = mejor;
            costo = costo(costos, recorrido);
        }
        return IntStream.of(recorrido).map(punto -> punto - 1).boxed().toList();
    }

    private static int[] vecinoMasCercano(double[][] costos) {
        int[] recorrido = new int[costos.length - 1];
        boolean[] visitado = new boolean[costos.length];
        int actual = 0;
        for (int i = 0; i < recorrido.length; i++) {
            int elegido = 0;
            for (int punto = 1; punto < costos.length; punto++) {
                if (!visitado[punto]
                        && (elegido == 0 || costos[actual][punto] < costos[actual][elegido])) {
                    elegido = punto;
                }
            }
            visitado[elegido] = true;
            recorrido[i] = elegido;
            actual = elegido;
        }
        return recorrido;
    }

    /** El primer cambio que abarata el recorrido, o un arreglo vacío si ninguno lo hace. */
    private static int[] primeraMejora(double[][] costos, int[] recorrido, double costo) {
        int n = recorrido.length;
        double limite = costo - MEJORA_MINIMA;
        // Or-opt: sacar un bloque y ponerlo en otra posición, derecho o al revés.
        for (int largo = 1; largo <= Math.min(BLOQUE_MAXIMO, n - 1); largo++) {
            for (int desde = 0; desde + largo <= n; desde++) {
                for (int hasta = 0; hasta + largo <= n; hasta++) {
                    int[] movido = mover(recorrido, desde, largo, hasta);
                    if (hasta != desde && costo(costos, movido) < limite) {
                        return movido;
                    }
                    invertir(movido, hasta, hasta + largo - 1);
                    if (costo(costos, movido) < limite) {
                        return movido;
                    }
                }
            }
        }
        // 2-opt: recorrer un segmento al revés. Con costos asimétricos cambia también su interior,
        // así que se recalcula el recorrido entero.
        for (int i = 0; i < n - 1; i++) {
            for (int j = i + 1; j < n; j++) {
                int[] invertido = recorrido.clone();
                invertir(invertido, i, j);
                if (costo(costos, invertido) < limite) {
                    return invertido;
                }
            }
        }
        return new int[0];
    }

    /** Copia del recorrido con el bloque que empieza en {@code desde} puesto en {@code hasta}. */
    private static int[] mover(int[] recorrido, int desde, int largo, int hasta) {
        int[] sinBloque = new int[recorrido.length - largo];
        System.arraycopy(recorrido, 0, sinBloque, 0, desde);
        System.arraycopy(recorrido, desde + largo, sinBloque, desde, sinBloque.length - desde);
        int[] movido = new int[recorrido.length];
        System.arraycopy(sinBloque, 0, movido, 0, hasta);
        System.arraycopy(recorrido, desde, movido, hasta, largo);
        System.arraycopy(sinBloque, hasta, movido, hasta + largo, sinBloque.length - hasta);
        return movido;
    }

    private static void invertir(int[] recorrido, int desde, int hasta) {
        for (int i = desde, j = hasta; i < j; i++, j--) {
            int auxiliar = recorrido[i];
            recorrido[i] = recorrido[j];
            recorrido[j] = auxiliar;
        }
    }

    private static double costo(double[][] costos, int[] recorrido) {
        double total = 0;
        int actual = 0;
        for (int punto : recorrido) {
            total += costos[actual][punto];
            actual = punto;
        }
        return total + costos[actual][0];
    }
}
