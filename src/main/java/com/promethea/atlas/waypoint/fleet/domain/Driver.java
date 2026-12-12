package com.promethea.atlas.waypoint.fleet.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Conductor. La relación con el vehículo no vive aquí sino en {@link DriverAssignment}, para que
 * una alerta antigua pueda saber quién conducía en ese momento.
 */
@Table("driver")
public record Driver(
        @Id @Nullable UUID id,
        String fullName,
        @Nullable String document,
        @CreatedDate @Nullable OffsetDateTime createdAt) {

    public static Driver nuevo(String fullName, @Nullable String document) {
        return new Driver(null, fullName, document, null);
    }

    public Driver {
        if (fullName.isBlank()) {
            throw new IllegalArgumentException("fullName no puede estar en blanco");
        }
    }
}
