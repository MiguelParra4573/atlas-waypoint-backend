package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo que dio revisar una lista.
 *
 * @param centro de donde sale todo
 * @param horario el que rige en el centro: con él se revisaron las fechas
 * @param filas una por fila pegada, en el mismo orden
 * @param cargas el peso de cada vehículo y día, en el orden en que aparecen en la lista
 */
public record Revision(
        DistributionCenter centro,
        WorkSchedule horario,
        List<Fila> filas,
        List<CargaDelDia> cargas) {

    public enum Estado {
        OK,
        ERROR,
        /** Sin errores, pero su ubicación la tiene que elegir una persona. */
        UNRESOLVED
    }

    /**
     * El resultado de una fila.
     *
     * @param candidatos los lugares entre los que elegir, si la dirección dio varios
     * @param paquete lo que se guardaría; solo en una fila {@link Estado#OK}
     */
    public record Fila(
            Estado estado,
            List<ErrorDeCampo> errores,
            @Nullable Punto ubicacion,
            List<Punto> candidatos,
            @Nullable Paquete paquete) {}

    /** Coordenadas con los seis decimales que guarda la base. */
    public record Punto(BigDecimal lat, BigDecimal lon, String texto) {}

    /** Una fila correcta, ya leída. Sin franja pegada, lleva el horario laboral del día. */
    public record Paquete(
            UUID vehicleId,
            LocalDate date,
            String code,
            String recipient,
            String address,
            int cargoKg,
            OffsetDateTime windowStart,
            OffsetDateTime windowEnd) {}

    /**
     * El peso de un vehículo en un día.
     *
     * @param totalKg lo pegado, más lo que ya lleva la jornada en borrador
     * @param capacityKg nulo si el vehículo no tiene límite
     * @param existingWorkdayId la jornada sin cancelar que ya tiene ese día
     */
    public record CargaDelDia(
            UUID vehicleId,
            String plate,
            LocalDate date,
            int totalKg,
            @Nullable Integer capacityKg,
            int excessKg,
            @Nullable UUID existingWorkdayId) {}
}
