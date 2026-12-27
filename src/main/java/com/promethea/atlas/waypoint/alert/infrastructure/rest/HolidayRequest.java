package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.CambioDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de alta y edición; el formato de fecha y clase lo valida el caso de uso. */
public record HolidayRequest(
        @NotBlank String date,
        @NotBlank @Size(max = Feriado.NOMBRE_MAXIMO) String name,
        @NotBlank String kind) {

    public HolidayRequest {
        name = name == null ? null : name.strip();
    }

    CambioDeFeriado aCambio() {
        return new CambioDeFeriado(date, name, kind);
    }
}
