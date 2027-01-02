package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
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

    /**
     * Guarda el plan de un borrador que ya existe, en una transacción: el orden de sus paradas, el
     * trazo y las paradas y paquetes que aún no tienen id. Borra las paradas y los paquetes
     * guardados que la jornada ya no trae; el código de uno borrado queda libre. Lo que ya estaba
     * guardado de un paquete no cambia. Sube la versión; falla con {@code WorkdayChangedException},
     * sin escribir, si la jornada ya no está en borrador o no sigue en la versión que trae.
     */
    Mono<Workday> guardarPlan(Workday jornada);

    Mono<Workday> buscarPorId(UUID id);

    /** Las jornadas del filtro, sin orden, en una sola consulta. */
    Flux<ResumenDeJornada> listar(FiltroDeJornadas filtro);

    /** El último intento de cada código que ya existe, en una sola consulta. */
    Flux<UltimoIntento> ultimosIntentos(Collection<String> codigos);

    /**
     * Las jornadas sin cancelar de esos vehículos en esas fechas, con su peso y sus paradas, en una
     * sola consulta.
     */
    Flux<JornadaVigente> vigentes(Collection<UUID> vehiculos, Collection<LocalDate> fechas);

    /**
     * Los paquetes pendientes sin jornada y los no entregados sin intento posterior, por código, en
     * una sola consulta. Las entregas sueltas no cuentan.
     */
    Flux<PaqueteSinProgramar> sinProgramar();

    /**
     * El último intento de un código.
     *
     * @param reusable si quedó libre al cancelarse su jornada, sin haber salido nunca: se puede
     *     volver a cargar, y al guardarlo toma los datos nuevos
     */
    record UltimoIntento(String packageCode, DeliveryStatus status, boolean reusable) {}

    record JornadaVigente(
            UUID id,
            UUID vehicleId,
            LocalDate date,
            UUID centerId,
            String centerName,
            WorkdayStatus status,
            int totalKg,
            List<Coordenada> paradas) {}

    record Coordenada(BigDecimal lat, BigDecimal lon) {}

    /**
     * Guarda el estado, la salida y el cierre solo si la jornada sigue en {@code previo} y en la
     * versión de {@code nueva}, y sube la versión. Devuelve {@code false}, sin escribir, si otro
     * cambio se adelantó. No toca sus paquetes: quien cambia el estado los mueve en la misma
     * transacción.
     */
    Mono<Boolean> transicionar(Workday nueva, WorkdayStatus previo);

    /**
     * Guarda el vehículo solo si la jornada sigue en el estado y la versión que trae, y sube la
     * versión. Devuelve {@code false}, sin escribir, si otro cambio se adelantó. Falla con {@code
     * WorkdayAlreadyExistsException} si ese vehículo ya tiene una ese día. Tampoco toca sus
     * paquetes.
     */
    Mono<Boolean> cambiarVehiculo(Workday nueva);

    /** Pone ese vehículo a todos los paquetes de la jornada; nulo, se lo quita. */
    Mono<Void> asignarPaquetes(UUID jornada, @Nullable UUID vehiculo);

    /** Deja los paquetes de la jornada sin jornada ni vehículo, con su código y su intento. */
    Mono<Void> soltarPaquetes(UUID jornada);
}
