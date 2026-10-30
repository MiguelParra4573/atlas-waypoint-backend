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
 * Vehículo de la flota. La placa es única y no se edita después del alta; el retiro es un cambio de
 * estado a {@link VehicleStatus#DECOMMISSIONED}, nunca un borrado físico.
 *
 * @param id nulo antes de insertar: lo genera Postgres con {@code gen_random_uuid()}
 * @param plate placa, única
 * @param capacityKg capacidad de carga en kilogramos; nula si no se conoce
 * @param createdBy usuario que dio el alta; lo rellena la auditoría, sin clave foránea hasta la
 *     Fase 2
 */
@Table("vehicle")
public record Vehicle(
        @Id @Nullable UUID id,
        String plate,
        String type,
        @Nullable Integer capacityKg,
        VehicleStatus status,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedBy @Nullable UUID updatedBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt) {

    /** Vehículo nuevo: el id lo genera Postgres y las fechas y el autor los pone la auditoría. */
    public static Vehicle nuevo(String plate, String type, @Nullable Integer capacityKg) {
        return new Vehicle(
                null, plate, type, capacityKg, VehicleStatus.IDLE, null, null, null, null);
    }

    /** Copia con otro estado, para las transiciones de {@link VehicleStatus}. */
    public Vehicle conEstado(VehicleStatus nuevo) {
        return new Vehicle(
                id, plate, type, capacityKg, nuevo, createdAt, createdBy, updatedBy, updatedAt);
    }
}
