package com.promethea.atlas.waypoint.alert.domain;

import java.time.LocalTime;

/** Un tramo del día con restricción: incluye su hora de inicio y excluye la de fin. */
public record FranjaHoraria(LocalTime inicio, LocalTime fin) {

    public FranjaHoraria {
        if (!fin.isAfter(inicio)) {
            throw new PicoYPlacaInvalidaException(
                    "timeRanges", "El fin de cada franja debe ser posterior a su inicio");
        }
    }

    public boolean contiene(LocalTime hora) {
        return !hora.isBefore(inicio) && hora.isBefore(fin);
    }

    /** Dos franjas que solo se tocan (una acaba donde empieza la otra) no se solapan. */
    public boolean seSolapaCon(FranjaHoraria otra) {
        return inicio.isBefore(otra.fin) && otra.inicio.isBefore(fin);
    }
}
