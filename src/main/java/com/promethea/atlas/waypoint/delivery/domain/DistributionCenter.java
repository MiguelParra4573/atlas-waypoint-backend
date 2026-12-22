package com.promethea.atlas.waypoint.delivery.domain;

import java.math.BigDecimal;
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
 * Centro de distribución: origen frecuente de las entregas (P20). Se da de baja con {@code active},
 * nunca se borra; la entrega copia sus datos y no lo referencia.
 */
@Table("distribution_center")
public record DistributionCenter(
        @Id @Nullable UUID id,
        String name,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable String address,
        boolean active,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt,
        @LastModifiedBy @Nullable UUID updatedBy) {

    public static DistributionCenter nuevo(
            String name, BigDecimal lat, BigDecimal lon, @Nullable String address) {
        return new DistributionCenter(null, name, lat, lon, address, true, null, null, null, null);
    }

    public DistributionCenter conDatos(
            String nuevoNombre, BigDecimal nuevaLat, BigDecimal nuevaLon, @Nullable String dir) {
        return new DistributionCenter(
                id,
                nuevoNombre,
                nuevaLat,
                nuevaLon,
                dir,
                active,
                createdAt,
                createdBy,
                updatedAt,
                updatedBy);
    }

    public DistributionCenter conActivo(boolean activo) {
        return new DistributionCenter(
                id, name, lat, lon, address, activo, createdAt, createdBy, updatedAt, updatedBy);
    }
}
