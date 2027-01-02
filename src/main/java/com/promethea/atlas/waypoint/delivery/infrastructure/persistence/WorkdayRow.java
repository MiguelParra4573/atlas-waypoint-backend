package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.PlannedRoute;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Table;

/** Fila de {@code workday}: la jornada sin sus paradas. */
@Table("workday")
record WorkdayRow(
        @Id @Nullable UUID id,
        UUID vehicleId,
        LocalDate workDate,
        UUID centerId,
        UUID originLocationId,
        WorkdayStatus status,
        int version,
        OffsetDateTime departureAt,
        OffsetDateTime returnLimitAt,
        int serviceMinutes,
        int breakMinutes,
        @Nullable String returnPolyline,
        @Nullable Integer distanceM,
        @Nullable Integer durationS,
        @Nullable OffsetDateTime plannedReturnAt,
        @Nullable OffsetDateTime loadedAt,
        @Nullable OffsetDateTime departedAt,
        boolean departureEstimated,
        @Nullable OffsetDateTime closedAt,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt,
        @LastModifiedBy @Nullable UUID updatedBy) {

    static WorkdayRow de(Workday jornada, UUID origen) {
        PlannedHours horas = jornada.hours();
        PlannedRoute ruta = jornada.route();
        return new WorkdayRow(
                jornada.id(),
                jornada.vehicleId(),
                jornada.date(),
                jornada.centerId(),
                origen,
                jornada.status(),
                jornada.version(),
                horas.departureAt(),
                horas.returnLimitAt(),
                horas.serviceMinutes(),
                horas.breakMinutes(),
                ruta == null ? null : ruta.returnPolyline(),
                ruta == null ? null : ruta.distanceM(),
                ruta == null ? null : ruta.durationS(),
                ruta == null ? null : ruta.plannedReturnAt(),
                jornada.loadedAt(),
                jornada.departedAt(),
                jornada.departureEstimated(),
                jornada.closedAt(),
                null,
                null,
                null,
                null);
    }

    Workday aDominio(Location origen, List<WorkdayStop> paradas) {
        return new Workday(
                id,
                version,
                vehicleId,
                workDate,
                centerId,
                origen,
                status,
                new PlannedHours(departureAt, returnLimitAt, serviceMinutes, breakMinutes),
                returnPolyline == null
                        ? null
                        : new PlannedRoute(returnPolyline, distanceM, durationS, plannedReturnAt),
                loadedAt,
                departedAt,
                departureEstimated,
                closedAt,
                paradas);
    }
}
