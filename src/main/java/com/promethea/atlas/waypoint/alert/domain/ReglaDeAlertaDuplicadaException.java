package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.List;

/** Ya hay una regla propia de esa condición para uno de los tipos de vehículo; sale como 409. */
public class ReglaDeAlertaDuplicadaException extends ConflictException {

    public ReglaDeAlertaDuplicadaException(AlertType condicion, List<String> vehicleTypes) {
        super(
                "Ya existe una regla propia de "
                        + nombreDe(condicion)
                        + " para alguno de estos tipos de vehículo: "
                        + String.join(", ", vehicleTypes));
    }

    private static String nombreDe(AlertType condicion) {
        return switch (condicion) {
            case SPEEDING -> "exceso de velocidad";
            case GEOFENCE_EXIT -> "salida de zona";
            case LONG_STOP -> "parada prolongada";
            case NO_SIGNAL -> "falta de señal";
            case DELIVERY_DELAYED -> "entrega retrasada";
            case PICO_Y_PLACA -> "pico y placa";
            case ZONE_ENTRY -> "entrada a una zona";
            case OFF_HOURS -> "movimiento fuera de horario";
        };
    }
}
