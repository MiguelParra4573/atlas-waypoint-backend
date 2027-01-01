package com.promethea.atlas.waypoint.simulator.domain;

import java.time.Duration;
import java.time.Instant;

/**
 * Un semáforo sobre el recorrido. Su ciclo es fijo y depende solo de la hora: los vehículos que
 * pasan por él ven el mismo color, sin coordinarse entre hilos.
 *
 * <p>El rojo dura mucho menos que los dos minutos de {@code LONG_STOP}: esperar en un semáforo no
 * es una parada prolongada.
 *
 * @param metros a cuántos metros de la salida del circuito está
 * @param desfase cuánto adelanta su ciclo, para que no cambien todos a la vez
 */
record Semaforo(double metros, Duration desfase) {

    static final Duration CICLO = Duration.ofSeconds(60);
    static final Duration ROJO = Duration.ofSeconds(25);

    /** El ciclo empieza en rojo. */
    boolean enRojo(Instant momento) {
        long enElCiclo =
                Math.floorMod(momento.toEpochMilli() + desfase.toMillis(), CICLO.toMillis());
        return enElCiclo < ROJO.toMillis();
    }
}
