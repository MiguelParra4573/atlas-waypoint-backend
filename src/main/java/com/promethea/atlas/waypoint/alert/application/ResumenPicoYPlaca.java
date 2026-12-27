package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.FranjaHoraria;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * El aviso previo de un día: si hay restricción, y para qué dígitos y vehículos.
 *
 * @param enabled si la regla está encendida
 * @param motivo por qué no hay restricción; nulo si la hay
 * @param feriado el nombre del feriado o de la suspensión; solo cuando es el motivo
 * @param digitos vacío si no hay restricción
 * @param franjas vacío si no hay restricción
 * @param vehiculos por placa; vacío si no hay restricción
 */
public record ResumenPicoYPlaca(
        LocalDate fecha,
        boolean enabled,
        @Nullable Motivo motivo,
        @Nullable String feriado,
        Set<Integer> digitos,
        List<FranjaHoraria> franjas,
        List<VehiculoVigilado> vehiculos) {

    /** Por qué un día no tiene restricción. */
    public enum Motivo {
        WEEKEND_OR_FREE_DAY,
        HOLIDAY,
        SUSPENSION,
        DISABLED
    }

    public boolean aplica() {
        return motivo == null;
    }

    static ResumenPicoYPlaca sinRestriccion(
            LocalDate fecha, boolean enabled, Motivo motivo, @Nullable String feriado) {
        return new ResumenPicoYPlaca(
                fecha, enabled, motivo, feriado, Set.of(), List.of(), List.of());
    }
}
