package com.promethea.atlas.waypoint.fleet.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Tipo de vehículo del catálogo (P19). Se da de baja, no se borra: un tipo inactivo no se ofrece a
 * vehículos nuevos pero se sigue mostrando en los que ya lo tienen.
 */
@Table("vehicle_type")
public record VehicleType(
        @Id String code,
        String name,
        boolean active,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt,
        @LastModifiedBy @Nullable UUID updatedBy) {

    private static final Pattern CODIGO = Pattern.compile("^[A-Z0-9_]{2,20}$");

    public VehicleType {
        if (!CODIGO.matcher(code).matches()) {
            throw new IllegalArgumentException("Código de tipo inválido: " + code);
        }
        if (name.isBlank() || name.length() > 120) {
            throw new IllegalArgumentException("El nombre debe tener de 1 a 120 caracteres.");
        }
    }

    public static VehicleType nuevo(String code, String name) {
        return new VehicleType(code, name, true, null, null, null, null);
    }

    public VehicleType renombrado(String nuevoNombre) {
        return new VehicleType(
                code, nuevoNombre, active, createdAt, createdBy, updatedAt, updatedBy);
    }

    public VehicleType conActividad(boolean nueva) {
        return new VehicleType(code, name, nueva, createdAt, createdBy, updatedAt, updatedBy);
    }
}
