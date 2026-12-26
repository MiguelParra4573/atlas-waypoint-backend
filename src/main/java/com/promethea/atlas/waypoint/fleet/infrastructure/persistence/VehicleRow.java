package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.time.LocalDate;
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
 * Fila de la tabla {@code vehicle}, tal como la lee y la escribe Spring Data R2DBC. Lleva un
 * componente por columna porque el framework arma el objeto llamando a este constructor con la fila
 * completa.
 *
 * <p>No tiene reglas de negocio: esas viven en {@code fleet.domain.Vehicle}. {@link VehicleMapper}
 * convierte entre las dos. Separar los dos modelos es la decisión del 2026-11-08 en {@code
 * ../docs/arquitectura.md} § Concesiones explícitas.
 *
 * @param id nulo antes de insertar: lo genera Postgres con {@code gen_random_uuid()}
 * @param capacityKg capacidad de carga en kilogramos; nula si no se conoce
 * @param createdBy usuario que dio el alta; lo rellena la auditoría, sin clave foránea hasta la
 *     Fase 2
 */
@Table("vehicle")
public record VehicleRow(
        @Id @Nullable UUID id,
        String plate,
        String type,
        @Nullable Integer capacityKg,
        VehicleStatus status,
        boolean picoPlacaExento,
        @Nullable String picoPlacaMotivo,
        @Nullable LocalDate picoPlacaExentoHasta,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedBy @Nullable UUID updatedBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt) {}
