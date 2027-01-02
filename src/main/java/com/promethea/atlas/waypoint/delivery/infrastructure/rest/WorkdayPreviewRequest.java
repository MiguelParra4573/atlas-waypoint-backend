package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.FilaPegada;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * La lista pegada, para revisarla o para guardarla. Los datos de cada fila llegan como texto (un
 * número también vale) y no se validan aquí: cada error va en su fila. El tope de filas es del
 * servicio.
 */
public record WorkdayPreviewRequest(
        @NotNull(message = "elige el centro de distribución") UUID centerId,
        @NotEmpty(message = "pega al menos una fila") List<@Nullable Row> rows) {

    public record Row(
            @Nullable String date,
            @Nullable String plate,
            @Nullable String code,
            @Nullable String recipient,
            @Nullable String address,
            @Nullable String cargoKg,
            @Nullable String windowStart,
            @Nullable String windowEnd,
            @Nullable String lat,
            @Nullable String lon) {}

    private static final Row VACIA =
            new Row(null, null, null, null, null, null, null, null, null, null);

    /** Una fila nula es una fila vacía: da sus errores como las demás. */
    List<FilaPegada> filas() {
        return rows.stream()
                .map(row -> row == null ? VACIA : row)
                .map(
                        row ->
                                new FilaPegada(
                                        row.date(),
                                        row.plate(),
                                        row.code(),
                                        row.recipient(),
                                        row.address(),
                                        row.cargoKg(),
                                        row.windowStart(),
                                        row.windowEnd(),
                                        row.lat(),
                                        row.lon()))
                .toList();
    }
}
