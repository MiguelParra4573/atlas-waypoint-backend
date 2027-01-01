package com.promethea.atlas.waypoint.simulator.domain;

import java.util.List;

/**
 * Una ruta predefinida con sus puntos en orden. Es {@code route} y {@code route_point} del backend:
 * insumo del simulador, no del dominio de entregas (G-WPT-003).
 *
 * <p>Necesita al menos dos puntos: con uno solo el vehículo se queda quieto, y la regla {@code
 * LONG_STOP} dispararía por un defecto del simulador y no por un hecho de negocio.
 *
 * @param semaforos a cuántos metros de la salida está cada uno; vacía si no se cargaron
 */
public record Ruta(String nombre, List<PuntoDeRuta> puntos, List<Double> semaforos) {

    /** Una ruta sin semáforos. */
    public Ruta(String nombre, List<PuntoDeRuta> puntos) {
        this(nombre, puntos, List.of());
    }

    public Ruta {
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("La ruta necesita un nombre");
        }
        if (puntos.size() < 2) {
            throw new IllegalArgumentException(
                    "La ruta " + nombre + " necesita al menos dos puntos");
        }
        if (semaforos.stream().anyMatch(metros -> !(metros >= 0))) {
            throw new IllegalArgumentException(
                    "Un semáforo de la ruta " + nombre + " está antes de la salida");
        }
        puntos = List.copyOf(puntos);
        semaforos = List.copyOf(semaforos);
    }

    /** Si termina donde empieza: un circuito que se recorre siempre en el mismo sentido. */
    public boolean esCerrada() {
        return puntos.get(0).equals(puntos.get(puntos.size() - 1));
    }
}
