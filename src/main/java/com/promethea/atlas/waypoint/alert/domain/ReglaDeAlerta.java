package com.promethea.atlas.waypoint.alert.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * La configuración vigente de un tipo de alerta (P18): si está encendido, con qué severidad nace y
 * los parámetros que aplican a su tipo; los demás van nulos.
 *
 * @param lecturasDeExceso N de {@code SPEEDING}: lecturas seguidas sobre el límite
 * @param paradaMinimaS X de {@code LONG_STOP}: segundos casi detenido
 * @param limiteGlobalKmh de {@code SPEEDING}: el límite cuando la geocerca no tiene uno
 * @param sinSenalS de {@code NO_SIGNAL}: segundos sin posición
 * @param updatedAt cuándo se cambió por última vez
 * @param updatedBy quién la cambió; nulo en la siembra
 */
public record ReglaDeAlerta(
        AlertType type,
        boolean enabled,
        AlertSeverity severity,
        @Nullable Integer lecturasDeExceso,
        @Nullable Integer paradaMinimaS,
        @Nullable Integer limiteGlobalKmh,
        @Nullable Integer sinSenalS,
        @Nullable OffsetDateTime updatedAt,
        @Nullable UUID updatedBy) {

    /**
     * Los valores sembrados por la migración 012: lo que usa el detector si la base no responde y
     * nunca se pudo leer.
     */
    public static ReglaDeAlerta porDefecto(AlertType type) {
        return switch (type) {
            case SPEEDING -> sembrada(type, 3, null, 90, null);
            case LONG_STOP -> sembrada(type, null, 120, null, null);
            case NO_SIGNAL -> sembrada(type, null, null, null, 60);
            case GEOFENCE_EXIT, DELIVERY_DELAYED -> sembrada(type, null, null, null, null);
        };
    }

    private static ReglaDeAlerta sembrada(
            AlertType type,
            @Nullable Integer lecturas,
            @Nullable Integer parada,
            @Nullable Integer limite,
            @Nullable Integer sinSenal) {
        return new ReglaDeAlerta(
                type, true, AlertSeverity.MEDIUM, lecturas, parada, limite, sinSenal, null, null);
    }
}
