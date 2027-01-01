package com.promethea.atlas.waypoint.alert.application;

import org.jspecify.annotations.Nullable;

/**
 * El límite de velocidad que rige para un vehículo en un punto.
 *
 * @param limiteKmh nulo si no hay ninguno configurado
 * @param zona la geocerca donde está el vehículo, aunque el límite no sea de ella; nula fuera de
 *     todas
 * @param deLaZona true si el límite es el de esa geocerca y no el de la regla
 */
public record LimiteEnPunto(@Nullable Integer limiteKmh, @Nullable String zona, boolean deLaZona) {

    /** El nombre de la geocerca que pone el límite; nulo si lo pone la regla. */
    public @Nullable String zonaDelLimite() {
        return deLaZona ? zona : null;
    }
}
