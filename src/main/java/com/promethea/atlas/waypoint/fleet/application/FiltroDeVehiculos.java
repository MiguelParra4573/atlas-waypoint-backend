package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * Filtros del listado de vehículos; nulo no filtra y los que vienen se cumplen todos a la vez.
 *
 * @param status nulo es la flota operativa (sin retirados)
 * @param placa trozo de placa en mayúsculas y sin guiones
 * @param type código del tipo de vehículo
 * @param exento si tiene, o no, una exención de pico y placa vigente en {@code hoy}
 */
public record FiltroDeVehiculos(
        @Nullable VehicleStatus status,
        @Nullable String placa,
        @Nullable String type,
        @Nullable Boolean exento,
        LocalDate hoy) {}
