package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.CambioDeFeriado;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Cuerpo de la carga masiva. No lleva anotaciones de validación: el caso de uso junta todos los
 * errores, y lo que falta llega como texto vacío.
 */
public record HolidayBulkRequest(
        @Nullable List<@Nullable Fila> holidays, @Nullable String onExisting) {

    public record Fila(@Nullable String date, @Nullable String name, @Nullable String kind) {}

    List<CambioDeFeriado> filas() {
        return holidays == null
                ? List.of()
                : holidays.stream().map(HolidayBulkRequest::aCambio).toList();
    }

    String siExiste() {
        return Objects.requireNonNullElse(onExisting, "");
    }

    private static CambioDeFeriado aCambio(@Nullable Fila fila) {
        if (fila == null) {
            return new CambioDeFeriado("", "", "");
        }
        return new CambioDeFeriado(
                Objects.requireNonNullElse(fila.date(), ""),
                Objects.requireNonNullElse(fila.name(), ""),
                Objects.requireNonNullElse(fila.kind(), ""));
    }
}
