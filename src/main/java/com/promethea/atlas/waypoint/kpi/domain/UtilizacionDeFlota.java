package com.promethea.atlas.waypoint.kpi.domain;

/**
 * KPI 4, utilización: qué parte de la flota operativa está trabajando.
 *
 * @param enUso vehículos en {@code ACTIVE}, el estado que escribe P13 al poner una entrega en curso
 *     (G-WPT-016, decidido)
 * @param operativos vehículos que no están {@code DECOMMISSIONED}
 */
public record UtilizacionDeFlota(long enUso, long operativos) {

    /*
    ESQUELETO · UtilizacionDeFlota
    Qué es     Record de dominio con la fórmula del KPI 4. Ya están los componentes.
    Orden      1 porcentaje.
    Terminaste UtilizacionDeFlotaTests pasa entera. Al terminar, borra este comentario.

    1 · porcentaje
    Firma     public double porcentaje()
    Hace      Igual que CumplimientoDeEntregas.porcentaje: si operativos es 0, devuelve 0; si no,
              (double) enUso * 100 / operativos.
    */
}
