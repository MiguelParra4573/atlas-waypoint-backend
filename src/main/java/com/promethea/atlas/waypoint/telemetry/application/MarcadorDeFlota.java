package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import org.jspecify.annotations.Nullable;

/**
 * Un marcador del mapa: la última posición, el límite de velocidad que rige ahí y, si el vehículo
 * sigue en el catálogo, su placa y su estado.
 */
public record MarcadorDeFlota(
        UltimaPosicion posicion,
        @Nullable String plate,
        @Nullable String status,
        LimiteEnPunto limite) {}
