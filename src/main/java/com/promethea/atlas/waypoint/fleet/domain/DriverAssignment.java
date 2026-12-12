package com.promethea.atlas.waypoint.fleet.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Asignación de un conductor a un vehículo durante un periodo. La vigente es la que tiene {@code
 * endedAt} nulo, y hay como máximo una por conductor y una por vehículo: lo garantizan dos índices
 * únicos parciales del esquema, no la aplicación.
 *
 * <p>{@code startedAt} no es un sello de auditoría sino un hecho de negocio: cuándo empezó a
 * conducir. Por eso lo fija quien crea la asignación y no la auditoría, que lo pondría siempre en
 * el instante del insert e impediría registrar un periodo pasado.
 *
 * <p>Por la misma razón {@code nueva} exige el instante y no tiene una sobrecarga que lo tome del
 * reloj del sistema: una regla de dominio que lee la hora no se puede probar sin mover el reloj de
 * la máquina. El instante entra desde la capa de aplicación, que es donde el reloj deja de ser un
 * detalle del dominio. Lo verifica {@code ConvencionesDeCodigoTests.el_reloj_entra_por_un_puerto}.
 */
@Table("driver_assignment")
public record DriverAssignment(
        @Id @Nullable UUID id,
        UUID driverId,
        UUID vehicleId,
        OffsetDateTime startedAt,
        @Nullable OffsetDateTime endedAt) {

    public static DriverAssignment nueva(UUID driverId, UUID vehicleId, OffsetDateTime inicio) {
        return new DriverAssignment(null, driverId, vehicleId, inicio, null);
    }

    /** Cierra la asignación. El esquema exige que el fin sea posterior al inicio. */
    public DriverAssignment cerrada(OffsetDateTime fin) {
        if (!vigente()) {
            throw new InvalidAssignmentPeriodException(
                    "La asignación ya no es vigente y no se puede cerrar de nuevo");
        }
        if (!fin.isAfter(startedAt)) {
            throw new InvalidAssignmentPeriodException(
                    "El fin de la asignación debe ser posterior al inicio");
        }
        return new DriverAssignment(id, driverId, vehicleId, startedAt, fin);
    }

    public boolean vigente() {
        return endedAt == null;
    }
}
