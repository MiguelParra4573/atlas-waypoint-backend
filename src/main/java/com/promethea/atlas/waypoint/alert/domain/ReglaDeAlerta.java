package com.promethea.atlas.waypoint.alert.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Una regla de alerta (P18): si está encendida, con qué severidad nace y los parámetros que aplican
 * a su tipo; los demás van nulos. Cada tipo tiene una regla de fábrica para toda la flota y puede
 * tener reglas propias, que la reemplazan para unos tipos de vehículo. Las excepciones son {@code
 * ZONE_ENTRY} y {@code OFF_HOURS}: no tienen regla de fábrica y sus propias se suman entre sí.
 *
 * @param lecturasDeExceso N de {@code SPEEDING}: lecturas seguidas sobre el límite
 * @param paradaMinimaS X de {@code LONG_STOP}: segundos casi detenido
 * @param limiteGlobalKmh de {@code SPEEDING}: el límite cuando la geocerca no tiene uno
 * @param sinSenalS de {@code NO_SIGNAL}: segundos sin posición
 * @param updatedAt cuándo se cambió por última vez
 * @param updatedBy quién la cambió; nulo en la siembra
 * @param id nulo solo en los valores de respaldo de {@link #porDefecto}
 * @param name el nombre de una regla propia; nulo en las de fábrica
 * @param vehicleTypes códigos de los tipos de vehículo de una regla propia; vacío en las de fábrica
 * @param geofenceId la zona de una regla {@code ZONE_ENTRY}; nula en las demás
 * @param horario cuándo vigila una regla {@code OFF_HOURS} o, si lo tiene, {@code ZONE_ENTRY}; nulo
 *     es siempre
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
        @Nullable UUID updatedBy,
        @Nullable UUID id,
        @Nullable String name,
        List<String> vehicleTypes,
        @Nullable UUID geofenceId,
        @Nullable Horario horario) {

    public ReglaDeAlerta {
        vehicleTypes = List.copyOf(vehicleTypes);
    }

    /**
     * Una regla sin zona ni horario: todas las condiciones menos las de zona y fuera de horario.
     */
    public ReglaDeAlerta(
            AlertType type,
            boolean enabled,
            AlertSeverity severity,
            @Nullable Integer lecturasDeExceso,
            @Nullable Integer paradaMinimaS,
            @Nullable Integer limiteGlobalKmh,
            @Nullable Integer sinSenalS,
            @Nullable OffsetDateTime updatedAt,
            @Nullable UUID updatedBy,
            @Nullable UUID id,
            @Nullable String name,
            List<String> vehicleTypes) {
        this(
                type,
                enabled,
                severity,
                lecturasDeExceso,
                paradaMinimaS,
                limiteGlobalKmh,
                sinSenalS,
                updatedAt,
                updatedBy,
                id,
                name,
                vehicleTypes,
                null,
                null);
    }

    /** Solo las reglas propias tienen nombre. */
    public boolean deFabrica() {
        return name == null;
    }

    /**
     * El límite de {@code SPEEDING} para un vehículo que está en una geocerca con ese límite, nulo
     * si no está en ninguna o no tiene. En la de fábrica la geocerca manda y el global es respaldo;
     * en una propia manda el menor de los dos.
     */
    public @Nullable Integer limiteDeVelocidad(@Nullable Integer deGeocerca) {
        if (deGeocerca == null) {
            return limiteGlobalKmh;
        }
        if (deFabrica() || limiteGlobalKmh == null) {
            return deGeocerca;
        }
        return Integer.valueOf(Math.min(deGeocerca, limiteGlobalKmh));
    }

    /**
     * Los valores sembrados por las migraciones 012 y 022: lo que usa el detector si la base no
     * responde y nunca se pudo leer.
     */
    public static ReglaDeAlerta porDefecto(AlertType type) {
        return switch (type) {
            case SPEEDING -> sembrada(type, 3, null, 90, null);
            case LONG_STOP -> sembrada(type, null, 120, null, null);
            case NO_SIGNAL -> sembrada(type, null, null, null, 60);
            case GEOFENCE_EXIT, DELIVERY_DELAYED -> sembrada(type, null, null, null, null);
            // Nace apagada: sin zona elegida no puede vigilar nada. Las de zona y fuera de horario
            // no tienen regla de fábrica: sin una propia no se vigila.
            case PICO_Y_PLACA, ZONE_ENTRY, OFF_HOURS ->
                    new ReglaDeAlerta(
                            type,
                            false,
                            AlertSeverity.MEDIUM,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            List.of());
        };
    }

    private static ReglaDeAlerta sembrada(
            AlertType type,
            @Nullable Integer lecturas,
            @Nullable Integer parada,
            @Nullable Integer limite,
            @Nullable Integer sinSenal) {
        return new ReglaDeAlerta(
                type,
                true,
                AlertSeverity.MEDIUM,
                lecturas,
                parada,
                limite,
                sinSenal,
                null,
                null,
                null,
                null,
                List.of());
    }
}
