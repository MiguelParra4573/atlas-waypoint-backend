package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import java.util.ArrayList;
import java.util.List;

/** Lo que hay que resolver antes de que el vehículo salga. */
public enum ProblemaDeJornada {
    VEHICLE_NOT_OPERATIONAL,
    OVER_CAPACITY,
    ROUTE_MISSING,
    /** El regreso previsto pasa de la hora límite. Avisa, pero no impide confirmar. */
    OVERTIME;

    boolean impideSalir() {
        return this != OVERTIME;
    }

    /** Una jornada que ya salió, se cerró o se canceló no tiene nada que resolver. */
    static List<ProblemaDeJornada> de(
            WorkdayStatus estado,
            VehiculoConConductor vehiculo,
            int totalKg,
            boolean conTrazo,
            int overtimeMinutes) {
        if (estado != WorkdayStatus.DRAFT && estado != WorkdayStatus.CONFIRMED) {
            return List.of();
        }
        List<ProblemaDeJornada> problemas = new ArrayList<>();
        if (!vehiculo.recibeEntregas()) {
            problemas.add(VEHICLE_NOT_OPERATIONAL);
        }
        Integer capacidad = vehiculo.capacityKg();
        if (capacidad != null && totalKg > capacidad) {
            problemas.add(OVER_CAPACITY);
        }
        if (!conTrazo) {
            problemas.add(ROUTE_MISSING);
        }
        if (overtimeMinutes > 0) {
            problemas.add(OVERTIME);
        }
        return problemas;
    }
}
