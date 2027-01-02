package com.promethea.atlas.waypoint.delivery.domain;

import java.time.OffsetDateTime;

/**
 * La ruta completa de una jornada, del centro al centro (G-WPT-057). El trazo de ida a cada parada
 * va en su {@link PlannedLeg}; aquí queda el del regreso.
 *
 * @param durationS de la salida al regreso: manejo, atención en las paradas y pausa
 */
public record PlannedRoute(
        String returnPolyline, int distanceM, int durationS, OffsetDateTime plannedReturnAt) {}
