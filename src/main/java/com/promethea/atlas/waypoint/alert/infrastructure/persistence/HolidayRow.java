package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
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

/** Fila de la tabla {@code holiday}. */
@Table("holiday")
public record HolidayRow(
        @Id @Nullable UUID id,
        LocalDate date,
        String name,
        ClaseDeFeriado kind,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @CreatedBy @Nullable UUID createdBy,
        @LastModifiedBy @Nullable UUID updatedBy,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt) {}
