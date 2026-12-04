package com.promethea.atlas.waypoint.delivery.domain;

import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Punto geográfico reutilizable como origen o destino de una entrega.
 *
 * @param radiusM radio en metros dentro del cual se considera que el vehículo está en el punto; lo
 *     usan la confirmación de entrega y la regla {@code LONG_STOP} para no alertar de paradas
 *     legítimas
 */
@Table("location")
public record Location(
        @Id @Nullable UUID id, String name, BigDecimal lat, BigDecimal lon, int radiusM) {

    public static Location nueva(String name, BigDecimal lat, BigDecimal lon, int radiusM) {
        return new Location(null, name, lat, lon, radiusM);
    }
}
