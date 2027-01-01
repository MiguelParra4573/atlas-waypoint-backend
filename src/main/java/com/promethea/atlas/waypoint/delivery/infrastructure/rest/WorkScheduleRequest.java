package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

/**
 * Aquí solo se comprueba presencia y formato; los topes y las reglas entre campos son del dominio.
 * {@code breakMinutes} nulo es sin pausa.
 */
public record WorkScheduleRequest(
        @NotNull(message = "los días son obligatorios") List<@NotNull(message = "el día es obligatorio") @Valid Dia> days,
        @NotNull(message = "los minutos de carga son obligatorios") Integer loadMinutes,
        @NotNull(message = "el margen de cierre es obligatorio") Integer closingMarginMinutes,
        @Nullable Integer breakMinutes,
        @NotNull(message = "la anticipación del aviso es obligatoria") Integer noticeMinutes,
        @NotNull(message = "los minutos de atención son obligatorios") Integer serviceMinutes) {

    public record Dia(
            @NotNull(message = "el día de la semana es obligatorio") @Min(value = 1, message = "el día va de 1 (lunes) a 7 (domingo)")
                    @Max(value = 7, message = "el día va de 1 (lunes) a 7 (domingo)")
                    Integer dayOfWeek,
            @NotBlank(message = "la hora de entrada es obligatoria") @Pattern(
                            regexp = DeliveryWindowTemplateRequest.HORA,
                            message = "la hora de entrada debe tener formato HH:mm")
                    String start,
            @NotBlank(message = "la hora de salida es obligatoria") @Pattern(
                            regexp = DeliveryWindowTemplateRequest.HORA,
                            message = "la hora de salida debe tener formato HH:mm")
                    String end) {}

    /** Solo se llama ya validado: los campos obligatorios no son nulos. */
    Mono<WorkSchedule> aHorario(@Nullable UUID centerId) {
        return Mono.fromCallable(
                () ->
                        new WorkSchedule(
                                centerId,
                                days.stream()
                                        .map(
                                                dia ->
                                                        new WorkSchedule.Day(
                                                                DayOfWeek.of(dia.dayOfWeek()),
                                                                LocalTime.parse(dia.start()),
                                                                LocalTime.parse(dia.end())))
                                        .toList(),
                                Objects.requireNonNull(loadMinutes),
                                Objects.requireNonNull(closingMarginMinutes),
                                breakMinutes,
                                Objects.requireNonNull(noticeMinutes),
                                Objects.requireNonNull(serviceMinutes)));
    }
}
