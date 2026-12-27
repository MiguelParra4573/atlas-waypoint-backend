package com.promethea.atlas.waypoint.fleet.application;

import org.jspecify.annotations.Nullable;

/**
 * Dónde está un punto respecto de las geocercas vigentes de un vehículo. Es lo que fleet exporta a
 * otros módulos, sin sus clases de dominio: alert lo usa para {@code SPEEDING} y {@code
 * GEOFENCE_EXIT} (P14).
 *
 * @param tieneZonas false si al vehículo no le aplica ninguna geocerca activa, asignada o global
 * @param dentro true si el punto cae en al menos una
 * @param limiteKmh el {@code speed_limit_kmh} de la geocerca donde está; nulo si no tiene o si está
 *     fuera de todas
 * @param zona el nombre de la geocerca donde está; fuera de todas, el de la única que le aplica, y
 *     nulo si le aplican varias
 */
public record SituacionEnZonas(
        boolean tieneZonas, boolean dentro, @Nullable Integer limiteKmh, @Nullable String zona) {}
