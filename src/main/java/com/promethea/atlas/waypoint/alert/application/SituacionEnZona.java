package com.promethea.atlas.waypoint.alert.application;

import org.jspecify.annotations.Nullable;

/**
 * Dónde está un vehículo respecto de sus geocercas vigentes, las asignadas y las globales.
 *
 * @param tieneZonas false si no le aplica ninguna geocerca: {@code GEOFENCE_EXIT} no se evalúa
 * @param dentro true si el punto cae en al menos una de ellas
 * @param limiteKmh el límite de la geocerca donde está; nulo si no tiene o si está fuera de todas
 */
public record SituacionEnZona(boolean tieneZonas, boolean dentro, @Nullable Integer limiteKmh) {}
