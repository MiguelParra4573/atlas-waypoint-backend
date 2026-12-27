package com.promethea.atlas.waypoint.alert.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * La única regla de pico y placa (P22): si está encendida, la geocerca del perímetro, el calendario
 * y los tipos de vehículo que no la cumplen.
 *
 * @param geofenceId nulo mientras no se elija la zona; sin zona no puede estar encendida
 * @param tiposExcluidos códigos de tipo de vehículo, ordenados y sin repetir
 * @param updatedAt el último guardado, o el de la siembra
 * @param updatedBy quién guardó; nulo en la siembra
 */
public record ConfiguracionPicoYPlaca(
        boolean enabled,
        AlertSeverity severity,
        @Nullable UUID geofenceId,
        CalendarioPicoYPlaca calendario,
        List<String> tiposExcluidos,
        @Nullable OffsetDateTime updatedAt,
        @Nullable UUID updatedBy) {

    public ConfiguracionPicoYPlaca {
        if (enabled && geofenceId == null) {
            throw new PicoYPlacaInvalidaException(
                    "geofenceId", "No se puede activar sin elegir la zona");
        }
        tiposExcluidos = tiposExcluidos.stream().distinct().sorted().toList();
    }

    /**
     * Si a un vehículo con esa placa y ese tipo le toca restricción ese día. La exención propia del
     * vehículo y su baja las decide quien pregunta: son datos de la flota.
     */
    public boolean restringe(String placa, String tipo, LocalDate fecha, boolean diaLibre) {
        return !tiposExcluidos.contains(tipo) && calendario.restringe(placa, fecha, diaLibre);
    }
}
