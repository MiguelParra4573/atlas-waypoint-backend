package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateDocumentException;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class DriverService {

    private final DriverStore driverStore;

    public DriverService(DriverStore driverStore) {
        this.driverStore = driverStore;
    }

    public Mono<Driver> crear(String fullName, @Nullable String document) {
        return Mono.defer(
                () -> {
                    if (document != null) {
                        return driverStore
                                .existeDocumento(document)
                                .flatMap(
                                        existe -> {
                                            if (existe) {
                                                return Mono.error(
                                                        () ->
                                                                new DuplicateDocumentException(
                                                                        document));
                                            } else {
                                                Driver conductor = Driver.nuevo(fullName, document);
                                                return driverStore.guardar(conductor);
                                            }
                                        });
                    } else {
                        Driver conductor = Driver.nuevo(fullName, null);
                        return driverStore.guardar(conductor);
                    }
                });
    }

    public Mono<PagedResult<Driver>> listar(PageParams pagina) {
        return Mono.zip(driverStore.listar(pagina).collectList(), driverStore.contar())
                .map(
                        tuple ->
                                new PagedResult<>(
                                        tuple.getT1(),
                                        pagina.page(),
                                        pagina.size(),
                                        tuple.getT2()));
    }
}
