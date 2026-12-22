package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.VehicleTypeStore;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateVehicleTypeException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class VehicleTypeStoreAdapter implements VehicleTypeStore {

    private final VehicleTypeRepository repository;
    private final R2dbcEntityTemplate plantilla;

    public VehicleTypeStoreAdapter(
            VehicleTypeRepository repository, R2dbcEntityTemplate plantilla) {
        this.repository = repository;
        this.plantilla = plantilla;
    }

    /** La clave es el código, ya conocido: {@code save} haría UPDATE, así que se inserta aparte. */
    @Override
    public Mono<VehicleType> crear(VehicleType tipo) {
        return plantilla
                .insert(VehicleType.class)
                .using(tipo)
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicateVehicleTypeException(tipo.code()));
    }

    @Override
    public Mono<VehicleType> actualizar(VehicleType tipo) {
        return repository
                .save(tipo)
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicateVehicleTypeException(tipo.name()));
    }

    @Override
    public Mono<VehicleType> buscar(String code) {
        return repository.findById(code);
    }

    @Override
    public Flux<VehicleType> listar(PageParams pagina, @Nullable Boolean active) {
        return repository.findPagina(active, pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contar(@Nullable Boolean active) {
        return repository.contar(active);
    }
}
