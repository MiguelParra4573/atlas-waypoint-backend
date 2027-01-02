package com.promethea.atlas.waypoint.delivery.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;

/**
 * Lo que da el horario en una fecha. En un día no laborable no hay salida ni regreso, y los minutos
 * de reparto son cero.
 */
public record WorkdayHours(
        LocalDate date,
        boolean workingDay,
        @Nullable OffsetDateTime departureAt,
        @Nullable OffsetDateTime returnLimitAt,
        int deliveryMinutes) {}
