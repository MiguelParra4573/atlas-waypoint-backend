package com.promethea.atlas.waypoint.simulator.domain;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Cómo maneja un vehículo sobre su recorrido: acelera y frena de forma gradual, y se detiene en los
 * semáforos en rojo. Entre dos lecturas calcula en pasos cortos, así que la velocidad publicada es
 * la que lleva en ese instante.
 */
class Conduccion {

    /** Lo que intenta hacer el conductor. */
    enum Maniobra {
        /** A velocidad de ciudad, respetando los semáforos. */
        NORMAL,
        /** Hasta la velocidad de exceso, sin parar en los semáforos. */
        EXCESO,
        /** Frena hasta detenerse y se queda ahí. */
        PARADA
    }

    static final Duration PASO = Duration.ofMillis(250);

    /** La velocidad de ciudad cambia de una cuadra a otra, entre estas dos. */
    static final int CIUDAD_MINIMA_KMH = 35;

    static final int CIUDAD_MAXIMA_KMH = 46;
    private static final double METROS_POR_CUADRA = 250;

    /** En m/s². */
    static final double ACELERACION = 1.8;

    static final double ACELERACION_DE_EXCESO = 3;

    /** Con la que planea detenerse. */
    private static final double FRENADO = 2;

    /** La más fuerte que usa; si ni con ella alcanza a parar, pasa. */
    static final double FRENADO_MAXIMO = 3.5;

    /** Se detiene un poco antes de la línea. */
    private static final double ANTES_DE_LA_LINEA_M = 0.5;

    private final Recorrido recorrido;
    private final Semaforos semaforos;
    private final double excesoMs;
    private double velocidadMs;

    Conduccion(Recorrido recorrido, Semaforos semaforos, double excesoKmh) {
        this.recorrido = recorrido;
        this.semaforos = semaforos;
        this.excesoMs = excesoKmh / 3.6;
    }

    double velocidadKmh() {
        return velocidadMs * 3.6;
    }

    /** Maneja durante ese tiempo, que termina en {@code hasta}. */
    void avanzar(Instant hasta, Duration transcurrido, Maniobra maniobra) {
        Duration falta = transcurrido;
        while (falta.isPositive()) {
            Duration paso = falta.compareTo(PASO) < 0 ? falta : PASO;
            unPaso(hasta.minus(falta), paso.toMillis() / 1000.0, maniobra);
            falta = falta.minus(paso);
        }
    }

    private void unPaso(Instant momento, double segundos, Maniobra maniobra) {
        double objetivo =
                switch (maniobra) {
                    case NORMAL -> Math.min(ciudadMs(), velocidadPorElSemaforo(momento));
                    case EXCESO -> excesoMs;
                    case PARADA -> 0;
                };
        double acelera = maniobra == Maniobra.EXCESO ? ACELERACION_DE_EXCESO : ACELERACION;
        double nueva =
                Math.clamp(
                        objetivo,
                        Math.max(0, velocidadMs - FRENADO_MAXIMO * segundos),
                        velocidadMs + acelera * segundos);
        recorrido.avanzar((velocidadMs + nueva) / 2 * segundos);
        velocidadMs = nueva;
    }

    private double ciudadMs() {
        int cuadra = (int) (recorrido.metros() / METROS_POR_CUADRA);
        int variedad = CIUDAD_MAXIMA_KMH - CIUDAD_MINIMA_KMH + 1;
        return (CIUDAD_MINIMA_KMH + Math.floorMod(cuadra * 7, variedad)) / 3.6;
    }

    /** La que permite detenerse a tiempo en el siguiente semáforo; sin tope si no hay que parar. */
    private double velocidadPorElSemaforo(Instant momento) {
        @Nullable Semaforo siguiente = semaforos.siguiente(recorrido.metros());
        if (siguiente == null || !siguiente.enRojo(momento)) {
            return Double.POSITIVE_INFINITY;
        }
        double falta = semaforos.distancia(recorrido.metros(), siguiente);
        if (velocidadMs * velocidadMs > 2 * FRENADO_MAXIMO * falta) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.sqrt(2 * FRENADO * Math.max(0, falta - ANTES_DE_LA_LINEA_M));
    }
}
