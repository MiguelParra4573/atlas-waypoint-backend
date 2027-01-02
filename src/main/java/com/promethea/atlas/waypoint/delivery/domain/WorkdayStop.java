package com.promethea.atlas.waypoint.delivery.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Una parada de la jornada, con los paquetes que se entregan en ella. Su orden es su lugar en
 * {@link Workday#stops()}.
 *
 * @param id nulo antes de guardar
 * @param location con id nulo si es nueva: se guarda junto con la jornada
 * @param leg nulo si falta el trazo
 * @param arrivedAt llegada real, que registra el GPS
 * @param departedAt salida real; solo la hay después de llegar
 */
public record WorkdayStop(
        @Nullable UUID id,
        Location location,
        @Nullable PlannedLeg leg,
        @Nullable OffsetDateTime arrivedAt,
        @Nullable OffsetDateTime departedAt,
        List<WorkdayPackage> packages) {

    public WorkdayStop {
        packages = List.copyOf(packages);
    }

    public static WorkdayStop nueva(
            Location location, @Nullable PlannedLeg leg, List<WorkdayPackage> packages) {
        return new WorkdayStop(null, location, leg, null, null, packages);
    }

    WorkdayStop conTramo(@Nullable PlannedLeg tramo) {
        return new WorkdayStop(id, location, tramo, arrivedAt, departedAt, packages);
    }

    WorkdayStop conPaquete(WorkdayPackage paquete) {
        List<WorkdayPackage> todos = Stream.concat(packages.stream(), Stream.of(paquete)).toList();
        return new WorkdayStop(id, location, leg, arrivedAt, departedAt, todos);
    }

    WorkdayStop sinPaquete(UUID deliveryId) {
        List<WorkdayPackage> quedan =
                packages.stream().filter(p -> !deliveryId.equals(p.deliveryId())).toList();
        return new WorkdayStop(id, location, leg, arrivedAt, departedAt, quedan);
    }
}
