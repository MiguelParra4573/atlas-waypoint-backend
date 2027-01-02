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
 * @param reusable falso en la que creó un paquete: solo sirve a su jornada
 */
@Table("location")
public record Location(
        @Id @Nullable UUID id,
        String name,
        BigDecimal lat,
        BigDecimal lon,
        int radiusM,
        boolean active,
        boolean reusable) {

    public static Location nueva(String name, BigDecimal lat, BigDecimal lon, int radiusM) {
        return new Location(null, name, lat, lon, radiusM, true, true);
    }

    /** La de un paquete: no aparece en la lista de puntos ni en los selectores. */
    public static Location dePaquete(String name, BigDecimal lat, BigDecimal lon, int radiusM) {
        return new Location(null, name, lat, lon, radiusM, true, false);
    }

    /** Si el punto dado queda a {@code radiusM} metros o menos del centro (G-WPT-002). */
    public boolean contiene(double latPunto, double lonPunto) {
        return Distancia.metros(lat.doubleValue(), lon.doubleValue(), latPunto, lonPunto)
                <= radiusM;
    }

    /** Si es la misma ubicación: las dos guardan seis decimales. */
    public boolean mismoPunto(Location otra) {
        return lat.compareTo(otra.lat) == 0 && lon.compareTo(otra.lon) == 0;
    }

    public Location desactivada() {
        return new Location(id, name, lat, lon, radiusM, false, reusable);
    }
}
