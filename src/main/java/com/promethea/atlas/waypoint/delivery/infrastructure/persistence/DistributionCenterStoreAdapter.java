package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.DistributionCenterStore;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.DuplicateNameException;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class DistributionCenterStoreAdapter implements DistributionCenterStore {

    private final DistributionCenterRepository centros;

    public DistributionCenterStoreAdapter(DistributionCenterRepository centros) {
        this.centros = centros;
    }

    @Override
    public Mono<DistributionCenter> guardar(DistributionCenter centro) {
        // Si dos altas con el mismo nombre se cruzan, la restricción única decide.
        return centros.save(centro)
                .onErrorMap(
                        ex ->
                                ex instanceof DataIntegrityViolationException
                                        && String.valueOf(ex.getMessage())
                                                .contains("uq_distribution_center_name"),
                        ex ->
                                new DuplicateNameException(
                                        "un centro de distribución", centro.name()));
    }

    @Override
    public Mono<DistributionCenter> buscarPorId(UUID id) {
        return centros.findById(id);
    }

    @Override
    public Flux<DistributionCenter> listar(@Nullable Boolean activo, PageParams pagina) {
        return centros.findPagina(activo, pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Flux<DistributionCenter> activos() {
        return centros.findActivos();
    }

    @Override
    public Mono<Long> contar(@Nullable Boolean activo) {
        return centros.contarPorActivo(activo);
    }

    @Override
    public Mono<Boolean> existeNombre(String nombre, @Nullable UUID excepto) {
        return centros.existeNombre(nombre, excepto);
    }
}
