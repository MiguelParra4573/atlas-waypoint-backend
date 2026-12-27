package com.promethea.atlas.waypoint.alert.domain;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.data.relational.core.mapping.Embedded;

/**
 * Por qué y dónde se abrió una alerta. Es el del momento de apertura; solo en {@code SPEEDING} la
 * medida sube después, si el episodio empeora.
 *
 * @param measuredValue km/h en {@code SPEEDING}; minutos en {@code LONG_STOP}, {@code NO_SIGNAL} y
 *     {@code DELIVERY_DELAYED} (en este, de retraso)
 * @param thresholdValue el límite vigente en la misma unidad; {@code DELIVERY_DELAYED} no lo tiene
 * @param zoneName la zona implicada, si la hay
 * @param punto dónde estaba el vehículo
 */
public record MotivoDeAlerta(
        @Nullable Double measuredValue,
        @Nullable Double thresholdValue,
        @Nullable String zoneName,
        @Embedded(onEmpty = Embedded.OnEmpty.USE_NULL) @Nullable PuntoGeo punto) {

    /** El de las alertas anteriores a que se guardara. */
    public static MotivoDeAlerta vacio() {
        return new MotivoDeAlerta(null, null, null, null);
    }

    public static MotivoDeAlerta en(PuntoGeo punto) {
        return new MotivoDeAlerta(null, null, null, punto);
    }

    public MotivoDeAlerta conZona(@Nullable String zona) {
        return new MotivoDeAlerta(measuredValue, thresholdValue, zona, punto);
    }

    public MotivoDeAlerta conMedida(double medida, @Nullable Double limite) {
        return new MotivoDeAlerta(medida, limite, zoneName, punto);
    }

    /** Una duración en minutos, con un decimal. */
    public static double minutos(Duration duracion) {
        return Math.round(duracion.toMillis() / 6_000d) / 10d;
    }
}
