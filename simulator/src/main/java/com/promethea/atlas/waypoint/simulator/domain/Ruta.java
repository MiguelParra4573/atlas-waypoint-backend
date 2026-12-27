package com.promethea.atlas.waypoint.simulator.domain;

import java.util.List;

/**
 * Una ruta predefinida con sus puntos en orden. Es {@code route} y {@code route_point} del backend:
 * insumo del simulador, no del dominio de entregas (G-WPT-003).
 *
 * <p>Necesita al menos dos puntos: con uno solo el vehículo se queda quieto, y la regla {@code
 * LONG_STOP} dispararía por un defecto del simulador y no por un hecho de negocio.
 */
public record Ruta(String nombre, List<PuntoDeRuta> puntos) {

    public Ruta {
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("La ruta necesita un nombre");
        }
        if (puntos.size() < 2) {
            throw new IllegalArgumentException(
                    "La ruta " + nombre + " necesita al menos dos puntos");
        }
        puntos = List.copyOf(puntos);
    }

    /** Si termina donde empieza: un circuito que se recorre siempre en el mismo sentido. */
    public boolean esCerrada() {
        return puntos.get(0).equals(puntos.get(puntos.size() - 1));
    }
}
