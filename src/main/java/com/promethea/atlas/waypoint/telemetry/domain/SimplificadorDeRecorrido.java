package com.promethea.atlas.waypoint.telemetry.domain;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Reduce un recorrido con Douglas-Peucker (G-WPT-041): descarta los puntos que se desvían de la
 * recta entre sus vecinos menos que la tolerancia, y conserva siempre el primero y el último.
 * Trabaja en metros sobre una proyección equirrectangular local, suficiente para un recorrido de
 * unas horas de un vehículo. Es iterativo: un recorrido de decenas de miles de puntos no desborda
 * la pila.
 */
public final class SimplificadorDeRecorrido {

    private static final double METROS_POR_GRADO = 111_320d;

    private SimplificadorDeRecorrido() {}

    /**
     * Devuelve los puntos tal cual si caben en {@code maximo}. Si no, aplica Douglas-Peucker con
     * {@code toleranciaMetros} y, mientras siga habiendo más de {@code maximo}, duplica la
     * tolerancia: el resultado nunca supera el tope (a lo sumo queda el primero y el último).
     */
    public static List<Position> reducir(
            List<Position> puntos, int maximo, double toleranciaMetros) {
        if (maximo < 2) {
            throw new IllegalArgumentException("El tope de puntos debe ser al menos 2");
        }
        if (puntos.size() <= maximo) {
            return puntos;
        }
        double[] x = new double[puntos.size()];
        double[] y = new double[puntos.size()];
        proyectar(puntos, x, y);
        double tolerancia = Math.max(toleranciaMetros, 0.1d);
        while (true) {
            List<Position> reducidos = douglasPeucker(puntos, x, y, tolerancia);
            if (reducidos.size() <= maximo) {
                return reducidos;
            }
            tolerancia *= 2;
        }
    }

    private static void proyectar(List<Position> puntos, double[] x, double[] y) {
        double lat0 = grados(puntos.getFirst().lat());
        double escalaX = Math.cos(Math.toRadians(lat0)) * METROS_POR_GRADO;
        for (int i = 0; i < puntos.size(); i++) {
            x[i] = grados(puntos.get(i).lon()) * escalaX;
            y[i] = grados(puntos.get(i).lat()) * METROS_POR_GRADO;
        }
    }

    private static double grados(BigDecimal valor) {
        return valor.doubleValue();
    }

    private static List<Position> douglasPeucker(
            List<Position> puntos, double[] x, double[] y, double tolerancia) {
        int n = puntos.size();
        boolean[] conservar = new boolean[n];
        conservar[0] = true;
        conservar[n - 1] = true;
        Deque<int[]> pendientes = new ArrayDeque<>();
        pendientes.push(new int[] {0, n - 1});
        while (!pendientes.isEmpty()) {
            int[] tramo = pendientes.pop();
            int inicio = tramo[0];
            int fin = tramo[1];
            double mayor = -1;
            int indice = -1;
            for (int i = inicio + 1; i < fin; i++) {
                double d = distanciaASegmento(x[i], y[i], x[inicio], y[inicio], x[fin], y[fin]);
                if (d > mayor) {
                    mayor = d;
                    indice = i;
                }
            }
            if (indice >= 0 && mayor > tolerancia) {
                conservar[indice] = true;
                pendientes.push(new int[] {inicio, indice});
                pendientes.push(new int[] {indice, fin});
            }
        }
        List<Position> resultado = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (conservar[i]) {
                resultado.add(puntos.get(i));
            }
        }
        return resultado;
    }

    private static double distanciaASegmento(
            double px, double py, double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double largo2 = dx * dx + dy * dy;
        if (largo2 == 0) {
            return Math.hypot(px - ax, py - ay);
        }
        double t = Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / largo2));
        return Math.hypot(px - (ax + t * dx), py - (ay + t * dy));
    }
}
