package com.promethea.atlas.waypoint.delivery.domain;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Orden de visita propuesto para las paradas de un vehículo. Es una sugerencia, no el óptimo.
 *
 * @param orden posiciones de las paradas en la lista recibida, en el orden de visita. Si hubo un
 *     fallo es el orden recibido, sin cambios
 * @param fallo nulo si el orden se calculó
 */
public record OrdenSugerido(List<Integer> orden, @Nullable FalloDeRuta fallo) {}
