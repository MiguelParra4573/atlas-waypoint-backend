package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import com.promethea.atlas.waypoint.delivery.application.Revision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/** {@code index} es la posición de la fila en la petición, desde 0. */
public record WorkdayPreviewResponse(List<Row> rows, List<Vehicle> vehicles) {

    public record Row(
            int index,
            String status,
            List<ErrorDeCampo> errors,
            @Nullable Point location,
            List<Point> candidates) {}

    public record Point(BigDecimal lat, BigDecimal lon, String text) {

        static Point desde(Revision.Punto punto) {
            return new Point(punto.lat(), punto.lon(), punto.texto());
        }
    }

    public record Vehicle(
            String plate,
            LocalDate date,
            int totalKg,
            @Nullable Integer capacityKg,
            int excessKg,
            @Nullable UUID existingWorkdayId) {}

    static WorkdayPreviewResponse desde(Revision revision) {
        return new WorkdayPreviewResponse(
                IntStream.range(0, revision.filas().size())
                        .mapToObj(i -> row(i, revision.filas().get(i)))
                        .toList(),
                revision.cargas().stream()
                        .map(
                                carga ->
                                        new Vehicle(
                                                carga.plate(),
                                                carga.date(),
                                                carga.totalKg(),
                                                carga.capacityKg(),
                                                carga.excessKg(),
                                                carga.existingWorkdayId()))
                        .toList());
    }

    private static Row row(int index, Revision.Fila fila) {
        Revision.Punto ubicacion = fila.ubicacion();
        return new Row(
                index,
                fila.estado().name(),
                fila.errores(),
                ubicacion == null ? null : Point.desde(ubicacion),
                fila.candidatos().stream().map(Point::desde).toList());
    }
}
