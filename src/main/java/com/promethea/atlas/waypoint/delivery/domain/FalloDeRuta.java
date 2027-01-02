package com.promethea.atlas.waypoint.delivery.domain;

import java.util.List;

/**
 * Por qué no hay orden sugerido o trazo.
 *
 * @param centro si el punto que falla es el centro de distribución
 * @param paradas posiciones, en la lista recibida, de las paradas que fallan; vacía si el motor no
 *     responde o no dice cuáles son
 */
public record FalloDeRuta(Motivo motivo, boolean centro, List<Integer> paradas) {

    public enum Motivo {
        /** El motor no respondió, tardó demasiado o respondió algo que no se entiende. */
        MOTOR_NO_DISPONIBLE,
        /** Hay un punto sin ninguna calle cerca. */
        PUNTO_SIN_CALLE,
        /** Los puntos están junto a calles, pero no se puede llegar en vehículo a alguno. */
        SIN_RUTA
    }
}
