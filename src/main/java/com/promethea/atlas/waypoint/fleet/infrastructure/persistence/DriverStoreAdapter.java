package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.DriverStore;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateDocumentException;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class DriverStoreAdapter implements DriverStore {

    private final DriverRepository driverRepository;

    public DriverStoreAdapter(DriverRepository driverRepository) {
        this.driverRepository = driverRepository;
    }

    @Override
    public Mono<Driver> guardar(Driver conductor) {
        return driverRepository
                .save(conductor)
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicateDocumentException(conductor.document()));
    }

    @Override
    public Mono<Driver> buscarPorId(UUID id) {
        return driverRepository.findById(id);
    }

    @Override
    public Mono<Boolean> existeDocumento(String document) {
        return driverRepository.existsByDocument(document);
    }

    @Override
    public Mono<Boolean> existeDocumentoDeOtro(String document, UUID id) {
        return driverRepository.existsByDocumentAndIdNot(document, id);
    }

    @Override
    public Flux<Driver> listar(PageParams pagina, @Nullable Boolean active) {
        return driverRepository.findPagina(active, pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contar(@Nullable Boolean active) {
        return driverRepository.contar(active);
    }
}
