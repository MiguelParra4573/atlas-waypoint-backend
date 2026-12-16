package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * La última posición conocida de un vehículo: lo que guarda {@code vehicle:{id}:last} en Redis y lo
 * que entrega el snapshot. Es una {@link Position} sin su id ni su hora de ingesta, que al tablero
 * no le sirven.
 */
public record UltimaPosicion(
        UUID vehicleId,
        OffsetDateTime ts,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable BigDecimal speedKmh,
        @Nullable Short headingDeg) {

    public static UltimaPosicion desde(Position position) {
        return new UltimaPosicion(
                position.vehicleId(),
                position.ts(),
                position.lat(),
                position.lon(),
                position.speedKmh(),
                position.headingDeg());
    }
}
