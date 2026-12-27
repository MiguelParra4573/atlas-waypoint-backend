package com.promethea.atlas.waypoint.alert.application;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * El horario de una regla propia tal como llega: días {@code MONDAY} a {@code SUNDAY} y horas
 * {@code HH:mm}. Se valida al guardar.
 */
public record CambioDeHorario(
        @Nullable List<@Nullable String> days, @Nullable String start, @Nullable String end) {}
