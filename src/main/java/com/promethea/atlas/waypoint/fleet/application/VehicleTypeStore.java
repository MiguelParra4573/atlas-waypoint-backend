package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface VehicleTypeStore {

    /**
     * Inserta; falla con {@code DuplicateVehicleTypeException} si el código o el nombre existen.
     */
    Mono<VehicleType> crear(VehicleType tipo);

    /** Actualiza; falla con {@code DuplicateVehicleTypeException} si el nombre es de otro tipo. */
    Mono<VehicleType> actualizar(VehicleType tipo);

    Mono<VehicleType> buscar(String code);

    /** Página por nombre; {@code active} nulo no filtra. */
    Flux<VehicleType> listar(PageParams pagina, @Nullable Boolean active);

    Mono<Long> contar(@Nullable Boolean active);
}
