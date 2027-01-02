package com.promethea.atlas.waypoint.delivery.domain;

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
 * Entrega planificada. Puede existir sin vehículo asignado: en ese caso {@code vehicleId} es nulo y
 * el estado sigue siendo {@code PENDING}.
 *
 * <p>La ventana planificada es obligatoria porque de ella dependen la regla {@code
 * DELIVERY_DELAYED} y el KPI de entregas a tiempo.
 *
 * @param packageCode código del paquete, si lo es: entonces pertenece a una jornada ({@link
 *     Workday}) y solo ella lo mueve. Nulo en una entrega suelta (G-WPT-053)
 */
@Table("delivery")
public record Delivery(
        @Id @Nullable UUID id,
        @Nullable UUID vehicleId,
        UUID originLocationId,
        UUID destinationLocationId,
        OffsetDateTime plannedStart,
        OffsetDateTime plannedEnd,
        @Nullable Integer cargoKg,
        DeliveryStatus status,
        @Nullable FailureReason failureReason,
        @Nullable OffsetDateTime actualDepartureAt,
        @Nullable OffsetDateTime actualArrivalAt,
        @Nullable OffsetDateTime originArrivedAt,
        @Nullable String packageCode,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedBy @Nullable UUID updatedBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt) {

    public Delivery {
        if (!plannedEnd.isAfter(plannedStart)) {
            throw new InvalidDeliveryWindowException(plannedStart, plannedEnd);
        }
        if (originLocationId.equals(destinationLocationId)) {
            throw new SameDeliveryLocationException();
        }
        if ((status == DeliveryStatus.NOT_DELIVERED) != (failureReason != null)) {
            throw new IllegalArgumentException("Solo una entrega no entregada lleva motivo");
        }
    }

    public Delivery conCarga(int kilos) {
        if (kilos <= 0) {
            throw new IllegalArgumentException("La carga debe ser mayor que cero");
        }
        return new Delivery(
                id,
                vehicleId,
                originLocationId,
                destinationLocationId,
                plannedStart,
                plannedEnd,
                kilos,
                status,
                failureReason,
                actualDepartureAt,
                actualArrivalAt,
                originArrivedAt,
                packageCode,
                createdAt,
                createdBy,
                updatedBy,
                updatedAt);
    }

    /**
     * Si el vehículo ya había estado en el origen antes de {@code momento}: sin eso, verlo fuera
     * del radio no es una salida, y una posición atrasada tampoco lo es.
     */
    public boolean estuvoEnElOrigenAntesDe(OffsetDateTime momento) {
        return originArrivedAt != null && momento.isAfter(originArrivedAt);
    }

    /** Un paquete no sigue el ciclo de las entregas sueltas: lo mueve su jornada. */
    public boolean esPaquete() {
        return packageCode != null;
    }

    public boolean admiteAsignacion() {
        // G-WPT-049: si ya salió, la hora de salida y el recorrido son del vehículo que la lleva.
        return status == DeliveryStatus.PENDING;
    }

    public static Delivery nueva(
            UUID originLocationId,
            UUID destinationLocationId,
            OffsetDateTime plannedStart,
            OffsetDateTime plannedEnd) {
        return new Delivery(
                null,
                null,
                originLocationId,
                destinationLocationId,
                plannedStart,
                plannedEnd,
                null,
                DeliveryStatus.PENDING,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    /** Con otro vehículo, la llegada al origen se descarta: la registró el anterior. */
    public Delivery asignadaA(UUID vehicle) {
        return new Delivery(
                id,
                vehicle,
                originLocationId,
                destinationLocationId,
                plannedStart,
                plannedEnd,
                cargoKg,
                status,
                failureReason,
                actualDepartureAt,
                actualArrivalAt,
                vehicle.equals(vehicleId) ? originArrivedAt : null,
                packageCode,
                createdAt,
                createdBy,
                updatedBy,
                updatedAt);
    }

    /** Salida real del origen: pasa a {@code IN_TRANSIT}. */
    public Delivery enTransito(OffsetDateTime salida) {
        return new Delivery(
                id,
                vehicleId,
                originLocationId,
                destinationLocationId,
                plannedStart,
                plannedEnd,
                cargoKg,
                DeliveryStatus.IN_TRANSIT,
                failureReason,
                salida,
                actualArrivalAt,
                originArrivedAt,
                packageCode,
                createdAt,
                createdBy,
                updatedBy,
                updatedAt);
    }

    public Delivery entregada(OffsetDateTime llegada) {
        return new Delivery(
                id,
                vehicleId,
                originLocationId,
                destinationLocationId,
                plannedStart,
                plannedEnd,
                cargoKg,
                DeliveryStatus.DELIVERED,
                failureReason,
                actualDepartureAt,
                llegada,
                originArrivedAt,
                packageCode,
                createdAt,
                createdBy,
                updatedBy,
                updatedAt);
    }

    public Delivery retrasada() {
        return new Delivery(
                id,
                vehicleId,
                originLocationId,
                destinationLocationId,
                plannedStart,
                plannedEnd,
                cargoKg,
                DeliveryStatus.DELAYED,
                failureReason,
                actualDepartureAt,
                actualArrivalAt,
                originArrivedAt,
                packageCode,
                createdAt,
                createdBy,
                updatedBy,
                updatedAt);
    }

    /** No hubo entrega: estado final, sin hora de llegada. */
    public Delivery noEntregada(FailureReason motivo) {
        return new Delivery(
                id,
                vehicleId,
                originLocationId,
                destinationLocationId,
                plannedStart,
                plannedEnd,
                cargoKg,
                DeliveryStatus.NOT_DELIVERED,
                motivo,
                actualDepartureAt,
                actualArrivalAt,
                originArrivedAt,
                packageCode,
                createdAt,
                createdBy,
                updatedBy,
                updatedAt);
    }

    /** Entregada dentro de la ventana planificada: numerador del KPI de entregas a tiempo. */
    public boolean aTiempo() {
        return status == DeliveryStatus.DELIVERED
                && actualArrivalAt != null
                && !actualArrivalAt.isAfter(plannedEnd);
    }
}
