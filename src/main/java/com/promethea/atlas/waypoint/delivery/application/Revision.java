package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException;
import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntFunction;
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

    /**
     * Para guardar hace falta que todas las filas estén bien y ubicadas; si no, falla con los
     * errores de todas.
     *
     * @param prefijo lo que va antes de cada campo, según la posición de su fila
     */
    void exigirSinErrores(IntFunction<String> prefijo) {
        List<ErrorDeCampo> errores = new ArrayList<>();
        for (int i = 0; i < filas.size(); i++) {
            Fila fila = filas.get(i);
            String antes = prefijo.apply(i);
            fila.errores()
                    .forEach(e -> errores.add(new ErrorDeCampo(antes + e.field(), e.message())));
            if (fila.estado() == Estado.UNRESOLVED) {
                errores.add(
                        new ErrorDeCampo(
                                antes + "address",
                                "Ubica la dirección en el mapa antes de guardar."));
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionMultipleException(errores);
        }
    }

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
            @Nullable Paquete paquete) {

        /** La jornada con el paquete de esta fila, que tiene que ser {@link Estado#OK}. */
        Workday sumarA(Workday jornada) {
            Paquete nuevo = Objects.requireNonNull(paquete);
            Punto punto = Objects.requireNonNull(ubicacion);
            return jornada.conPaquete(
                    Location.dePaquete(
                            nuevo.address(),
                            punto.lat(),
                            punto.lon(),
                            LocationService.RADIO_POR_DEFECTO),
                    WorkdayPackage.nuevo(
                            nuevo.code(),
                            1,
                            nuevo.recipient(),
                            nuevo.cargoKg(),
                            nuevo.windowStart(),
                            nuevo.windowEnd()));
        }
    }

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
