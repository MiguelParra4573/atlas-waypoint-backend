package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Una jornada en la lista, sin sus paradas.
 *
 * @param distanceM nulo si falta el trazo, igual que {@code plannedReturnAt}
 */
public record ResumenDeJornada(
        UUID id,
        int version,
        LocalDate date,
        UUID vehicleId,
        UUID centerId,
        String centerName,
        WorkdayStatus status,
        PlannedHours hours,
        int stopCount,
        int packageCount,
        int totalKg,
        @Nullable Integer distanceM,
        @Nullable OffsetDateTime plannedReturnAt) {

    public int overtimeMinutes() {
        return plannedReturnAt == null ? 0 : hours.minutosDeExceso(plannedReturnAt);
    }
}
