package com.promethea.atlas.waypoint.kpi.domain;

/**
 * KPI 4, utilización: qué parte de la flota operativa está trabajando.
 *
 * @param enUso vehículos en {@code ACTIVE}, el estado que escribe P13 al poner una entrega en curso
 *     (G-WPT-016, decidido)
 * @param operativos vehículos que no están {@code DECOMMISSIONED}
 */
public record UtilizacionDeFlota(long enUso, long operativos) {

    /** Porcentaje de 0 a 100; sin vehículos operativos es 0. */
    public double porcentaje() {
        if (operativos == 0) {
            return 0;
        }
        return (double) enUso * 100 / operativos;
    }
}
