package com.promethea.atlas.waypoint.alert.application;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** Lo que un ADMIN envía para una regla propia; todo se valida al guardar. */
public record CambioDeReglaPropia(
        @Nullable String type,
        @Nullable String name,
        @Nullable List<@Nullable String> vehicleTypes,
        CambioDeRegla regla,
        @Nullable String geofenceId,
        @Nullable CambioDeHorario horario) {

    /** Sin zona ni horario: las condiciones de velocidad, parada y señal. */
    public CambioDeReglaPropia(
            @Nullable String type,
            @Nullable String name,
            @Nullable List<@Nullable String> vehicleTypes,
            CambioDeRegla regla) {
        this(type, name, vehicleTypes, regla, null, null);
    }
}
