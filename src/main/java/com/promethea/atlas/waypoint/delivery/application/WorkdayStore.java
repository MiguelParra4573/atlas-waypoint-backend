package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Puerto de salida de las jornadas, con sus paradas y paquetes. */
public interface WorkdayStore {

    /**
     * Guarda la jornada entera en una transacción: o todo o nada. Las ubicaciones sin id se crean.
     * Los paquetes quedan sin vehículo, que se les asigna al confirmar. Falla con {@code
     * WorkdayAlreadyExistsException} si el vehículo ya tiene una ese día, y con {@code
     * PackageCodeInUseException} si un código ya está en uso.
     */
    Mono<Workday> crear(Workday jornada);

    Mono<Workday> buscarPorId(UUID id);

    /**
     * Guarda el estado, la salida y el cierre solo si la jornada sigue en {@code previo} y en la
     * versión de {@code nueva}, y sube la versión. Devuelve {@code false}, sin escribir, si otro
     * cambio se adelantó. No toca sus paquetes: quien cambia el estado los mueve en la misma
     * transacción.
     */
    Mono<Boolean> transicionar(Workday nueva, WorkdayStatus previo);
}
