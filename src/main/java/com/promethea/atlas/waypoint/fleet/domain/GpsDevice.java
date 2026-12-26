package com.promethea.atlas.waypoint.fleet.domain;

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
 * Dispositivo GPS (P19). Se da de baja, no se borra; dado de baja deja de estar en su vehículo.
 * Como {@link Driver}, es a la vez dominio y fila: la tabla es plana y sin reglas que la separen.
 */
@Table("gps_device")
public record GpsDevice(
        @Id @Nullable UUID id,
        String imei,
        String model,
        @Nullable UUID vehicleId,
        boolean active,
        @Nullable String ingestTokenHash,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt,
        @LastModifiedBy @Nullable UUID updatedBy) {

    public GpsDevice {
        if (!imei.matches("[0-9]{15}")) {
            throw new IllegalArgumentException("El IMEI debe tener 15 dígitos: " + imei);
        }
        if (model.isBlank() || model.length() > 80) {
            throw new IllegalArgumentException("El modelo debe tener de 1 a 80 caracteres.");
        }
    }

    public static GpsDevice nuevo(String imei, String model) {
        return new GpsDevice(null, imei, model, null, true, null, null, null, null, null);
    }

    public GpsDevice editado(String nuevoImei, String nuevoModelo) {
        return new GpsDevice(
                id,
                nuevoImei,
                nuevoModelo,
                vehicleId,
                active,
                ingestTokenHash,
                createdAt,
                createdBy,
                updatedAt,
                updatedBy);
    }

    public GpsDevice conVehiculo(@Nullable UUID nuevoVehiculo) {
        return new GpsDevice(
                id,
                imei,
                model,
                nuevoVehiculo,
                active,
                ingestTokenHash,
                createdAt,
                createdBy,
                updatedAt,
                updatedBy);
    }

    /** Guarda el hash del token de ingesta; uno nuevo invalida el anterior. */
    public GpsDevice conTokenHash(String nuevoHash) {
        return new GpsDevice(
                id, imei, model, vehicleId, active, nuevoHash, createdAt, createdBy, updatedAt,
                updatedBy);
    }

    public boolean tieneToken() {
        return ingestTokenHash != null;
    }

    /** Dar de baja libera el vehículo; reactivar lo deja libre. */
    public GpsDevice conActividad(boolean nueva) {
        return new GpsDevice(
                id,
                imei,
                model,
                nueva ? vehicleId : null,
                nueva,
                ingestTokenHash,
                createdAt,
                createdBy,
                updatedAt,
                updatedBy);
    }
}
