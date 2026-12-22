package com.promethea.atlas.waypoint.delivery.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Plantilla de ventana horaria (P20): solo horas, sin fecha, dentro del mismo día. La fecha la pone
 * quien crea la entrega, en la zona de la operación.
 */
@Table("delivery_window_template")
public record DeliveryWindowTemplate(
        @Id @Nullable UUID id,
        String name,
        LocalTime startTime,
        LocalTime endTime,
        boolean active,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt,
        @LastModifiedBy @Nullable UUID updatedBy) {

    /** Zona horaria de la operación: la fecha de la entrega es una fecha local de Guayaquil. */
    public static final ZoneId ZONA = ZoneId.of("America/Guayaquil");

    public DeliveryWindowTemplate {
        if (!endTime.isAfter(startTime)) {
            throw new InvalidTemplateRangeException();
        }
    }

    public static DeliveryWindowTemplate nueva(String name, LocalTime inicio, LocalTime fin) {
        return new DeliveryWindowTemplate(null, name, inicio, fin, true, null, null, null, null);
    }

    public DeliveryWindowTemplate conDatos(String nuevoNombre, LocalTime inicio, LocalTime fin) {
        return new DeliveryWindowTemplate(
                id, nuevoNombre, inicio, fin, active, createdAt, createdBy, updatedAt, updatedBy);
    }

    public DeliveryWindowTemplate conActivo(boolean activo) {
        return new DeliveryWindowTemplate(
                id, name, startTime, endTime, activo, createdAt, createdBy, updatedAt, updatedBy);
    }

    public OffsetDateTime inicioEn(LocalDate fecha) {
        return fecha.atTime(startTime).atZone(ZONA).toOffsetDateTime();
    }

    public OffsetDateTime finEn(LocalDate fecha) {
        return fecha.atTime(endTime).atZone(ZONA).toOffsetDateTime();
    }
}
