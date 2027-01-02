package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.application.WorkScheduleStore;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import io.r2dbc.spi.Readable;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class WorkScheduleStoreAdapter implements WorkScheduleStore {

    private static final String SELECCION =
            """
            SELECT s.id, s.center_id, s.load_minutes, s.closing_margin_minutes, s.break_minutes,
                   s.notice_minutes, s.service_minutes, d.day_of_week, d.start_time, d.end_time
            FROM work_schedule s
            JOIN work_schedule_day d ON d.schedule_id = s.id
            LEFT JOIN distribution_center c ON c.id = s.center_id
            """;

    private static final String ORDEN = " ORDER BY c.name NULLS FIRST, s.id, d.day_of_week";

    /** El bloqueo de la fila que toma el upsert pone en fila a dos guardados simultáneos. */
    private static final String GUARDAR =
            """
            INSERT INTO work_schedule
              (center_id, load_minutes, closing_margin_minutes, break_minutes, notice_minutes,
               service_minutes)
            VALUES (:centro, :carga, :margen, :pausa, :aviso, :atencion)
            ON CONFLICT (center_id) DO UPDATE SET
              load_minutes = EXCLUDED.load_minutes,
              closing_margin_minutes = EXCLUDED.closing_margin_minutes,
              break_minutes = EXCLUDED.break_minutes,
              notice_minutes = EXCLUDED.notice_minutes,
              service_minutes = EXCLUDED.service_minutes
            RETURNING id
            """;

    private final DatabaseClient client;

    public WorkScheduleStoreAdapter(DatabaseClient client) {
        this.client = client;
    }

    private record Fila(
            UUID id,
            @Nullable UUID centro,
            int carga,
            int margen,
            @Nullable Integer pausa,
            int aviso,
            int atencion,
            WorkSchedule.Day dia) {}

    @Override
    public Flux<WorkSchedule> listar() {
        return agrupar(client.sql(SELECCION + ORDEN).map(WorkScheduleStoreAdapter::fila).all());
    }

    @Override
    public Mono<WorkSchedule> vigente(@Nullable UUID centerId) {
        // El general queda primero (nombre nulo): si el centro tiene el suyo, es el último.
        var consulta =
                client.sql(
                        SELECCION + " WHERE s.center_id IS NULL OR s.center_id = :centro" + ORDEN);
        consulta =
                centerId == null
                        ? consulta.bindNull("centro", UUID.class)
                        : consulta.bind("centro", centerId);
        return agrupar(consulta.map(WorkScheduleStoreAdapter::fila).all()).takeLast(1).next();
    }

    @Override
    public Mono<Void> guardar(WorkSchedule horario) {
        var upsert =
                client.sql(GUARDAR)
                        .bind("carga", horario.loadMinutes())
                        .bind("margen", horario.closingMarginMinutes())
                        .bind("aviso", horario.noticeMinutes())
                        .bind("atencion", horario.serviceMinutes());
        UUID centro = horario.centerId();
        upsert =
                centro == null
                        ? upsert.bindNull("centro", UUID.class)
                        : upsert.bind("centro", centro);
        Integer pausa = horario.breakMinutes();
        upsert =
                pausa == null
                        ? upsert.bindNull("pausa", Integer.class)
                        : upsert.bind("pausa", pausa);
        return upsert.map(fila -> Objects.requireNonNull(fila.get("id", UUID.class)))
                .one()
                .flatMap(id -> reemplazarDias(id, horario.days()));
    }

    @Override
    public Mono<Void> borrarDeCentro(UUID centerId) {
        return client.sql("DELETE FROM work_schedule WHERE center_id = :centro")
                .bind("centro", centerId)
                .then();
    }

    private Mono<Void> reemplazarDias(UUID id, List<WorkSchedule.Day> dias) {
        return client.sql("DELETE FROM work_schedule_day WHERE schedule_id = :id")
                .bind("id", id)
                .then()
                .thenMany(Flux.fromIterable(dias))
                .concatMap(
                        dia ->
                                client.sql(
                                                "INSERT INTO work_schedule_day"
                                                        + " (schedule_id, day_of_week, start_time,"
                                                        + " end_time)"
                                                        + " VALUES (:id, :dia, :inicio, :fin)")
                                        .bind("id", id)
                                        .bind("dia", dia.dayOfWeek().getValue())
                                        .bind("inicio", dia.start())
                                        .bind("fin", dia.end())
                                        .then())
                .then();
    }

    /** Una fila por día: las consecutivas del mismo horario forman uno. */
    private static Flux<WorkSchedule> agrupar(Flux<Fila> filas) {
        return filas.bufferUntilChanged(Fila::id)
                .map(
                        grupo -> {
                            Fila primera = grupo.get(0);
                            return new WorkSchedule(
                                    primera.centro(),
                                    grupo.stream().map(Fila::dia).toList(),
                                    primera.carga(),
                                    primera.margen(),
                                    primera.pausa(),
                                    primera.aviso(),
                                    primera.atencion());
                        });
    }

    private static Fila fila(Readable fila) {
        return new Fila(
                Objects.requireNonNull(fila.get("id", UUID.class)),
                fila.get("center_id", UUID.class),
                entero(fila, "load_minutes"),
                entero(fila, "closing_margin_minutes"),
                fila.get("break_minutes", Integer.class),
                entero(fila, "notice_minutes"),
                entero(fila, "service_minutes"),
                new WorkSchedule.Day(
                        DayOfWeek.of(entero(fila, "day_of_week")),
                        Objects.requireNonNull(fila.get("start_time", LocalTime.class)),
                        Objects.requireNonNull(fila.get("end_time", LocalTime.class))));
    }

    private static int entero(Readable fila, String columna) {
        return Objects.requireNonNull(fila.get(columna, Integer.class));
    }
}
