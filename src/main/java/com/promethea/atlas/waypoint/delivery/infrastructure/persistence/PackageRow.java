package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Fila de {@code delivery} vista como paquete de una jornada. La misma tabla, vista como entrega
 * suelta, es {@code Delivery}.
 */
@Table("delivery")
record PackageRow(
        @Id @Nullable UUID id,
        UUID workdayId,
        UUID workdayStopId,
        UUID originLocationId,
        UUID destinationLocationId,
        String packageCode,
        int attempt,
        String recipient,
        int cargoKg,
        OffsetDateTime plannedStart,
        OffsetDateTime plannedEnd,
        DeliveryStatus status,
        @Nullable FailureReason failureReason,
        boolean loaded,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt,
        @LastModifiedBy @Nullable UUID updatedBy) {

    static PackageRow de(WorkdayPackage paquete, WorkdayRow jornada, WorkdayStopRow parada) {
        return new PackageRow(
                paquete.deliveryId(),
                jornada.id(),
                parada.id(),
                jornada.originLocationId(),
                parada.locationId(),
                paquete.code(),
                paquete.attempt(),
                paquete.recipient(),
                paquete.cargoKg(),
                paquete.windowStart(),
                paquete.windowEnd(),
                paquete.status(),
                paquete.failureReason(),
                paquete.loaded(),
                null,
                null,
                null,
                null);
    }

    WorkdayPackage aDominio() {
        return new WorkdayPackage(
                id,
                packageCode,
                attempt,
                recipient,
                cargoKg,
                plannedStart,
                plannedEnd,
                status,
                failureReason,
                loaded);
    }
}
