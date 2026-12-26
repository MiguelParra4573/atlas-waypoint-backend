package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.domain.Feriado;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record HolidayResponse(UUID id, LocalDate date, String name, String kind) {

    static HolidayResponse desde(Feriado feriado) {
        return new HolidayResponse(
                Objects.requireNonNull(feriado.id()),
                feriado.fecha(),
                feriado.nombre(),
                feriado.clase().name());
    }
}
