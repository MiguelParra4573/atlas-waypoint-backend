package com.promethea.atlas.waypoint.telemetry.application;

import org.jspecify.annotations.Nullable;

/**
 * Un marcador del mapa: la última posición y, si el vehículo sigue en el catálogo, su placa y su
 * estado.
 */
public record MarcadorDeFlota(
        UltimaPosicion posicion, @Nullable String plate, @Nullable String status) {}
