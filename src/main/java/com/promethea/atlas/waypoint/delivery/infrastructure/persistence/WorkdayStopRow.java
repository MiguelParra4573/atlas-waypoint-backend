package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PlannedLeg;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Fila de {@code workday_stop}. {@code position} empieza en 1. */
@Table("workday_stop")
record WorkdayStopRow(
        @Id @Nullable UUID id,
        UUID workdayId,
        UUID locationId,
        int position,
        @Nullable String legPolyline,
        @Nullable OffsetDateTime plannedArrivalAt,
        @Nullable OffsetDateTime arrivedAt,
        @Nullable OffsetDateTime departedAt) {

    static WorkdayStopRow de(WorkdayStop parada, UUID jornada, UUID ubicacion, int position) {
        PlannedLeg tramo = parada.leg();
        return new WorkdayStopRow(
                parada.id(),
                jornada,
                ubicacion,
                position,
                tramo == null ? null : tramo.polyline(),
                tramo == null ? null : tramo.plannedArrivalAt(),
                parada.arrivedAt(),
                parada.departedAt());
    }

    WorkdayStop aDominio(Location ubicacion, List<WorkdayPackage> paquetes) {
        return new WorkdayStop(
                id,
                ubicacion,
                legPolyline == null ? null : new PlannedLeg(legPolyline, plannedArrivalAt),
                arrivedAt,
                departedAt,
                paquetes);
    }
}
