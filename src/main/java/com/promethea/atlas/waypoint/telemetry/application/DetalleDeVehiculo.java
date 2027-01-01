package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import org.jspecify.annotations.Nullable;

/**
 * La respuesta de la etapa 1 de P12: la ficha y la última posición conocida, nula si el vehículo
 * nunca mandó telemetría. La posición trae su {@code ts}: si viene del histórico puede ser de hace
 * horas, y la pantalla tiene que mostrar esa hora (V-WPT-13). El límite de velocidad es el que rige
 * en esa posición; nulo si no hay posición.
 */
public record DetalleDeVehiculo(
        FichaDeVehiculo ficha, @Nullable Position ultimaPosicion, @Nullable LimiteEnPunto limite) {}
