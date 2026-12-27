package com.promethea.atlas.waypoint.alert.application;

import java.util.UUID;

/**
 * Lo que el pico y placa necesita de un vehículo en una fecha dada.
 *
 * @param operativo false si está dado de baja
 * @param exento si tiene una exención vigente en la fecha por la que se preguntó
 */
public record VehiculoVigilado(
        UUID id, String placa, String tipo, boolean operativo, boolean exento) {}
