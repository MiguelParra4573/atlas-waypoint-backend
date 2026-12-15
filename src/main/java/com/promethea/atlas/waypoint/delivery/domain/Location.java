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
 * @param active falso cuando el punto se dio de baja: deja de listarse, pero las entregas que lo
 *     usan lo conservan (decisión G-WPT-028)
 */
@Table("location")
public record Location(
        @Id @Nullable UUID id,
        String name,
        BigDecimal lat,
        BigDecimal lon,
        int radiusM,
        boolean active) {

    public static Location nueva(String name, BigDecimal lat, BigDecimal lon, int radiusM) {
        return new Location(null, name, lat, lon, radiusM, true);
    }

    /*
    ESQUELETO · contiene   (P13)
    Firma     public boolean contiene(double latPunto, double lonPunto)
    Devuelve  true si el punto está a radiusM metros o menos del centro.
    Hace      Distancia.metros(lat.doubleValue(), lon.doubleValue(), latPunto, lonPunto) y la
              compara con radiusM.
    Por qué   La salida del origen y la llegada al destino se deciden contra el radio, no contra
              el texto de una dirección (G-WPT-002).
    Terminaste DistanciaTests.contieneSoloDentroDelRadio pasa. Al terminar, borra este comentario.
    */

    public Location desactivada() {
        return new Location(id, name, lat, lon, radiusM, false);
    }
}
