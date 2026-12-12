package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.LocationStore;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.LocationInUseException;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class LocationStoreAdapter implements LocationStore {

    private final LocationRepository puntos;
    private final DeliveryRepository delivery;

    public LocationStoreAdapter(LocationRepository puntos, DeliveryRepository delivery) {
        this.puntos = puntos;
        this.delivery = delivery;
    }

    @Override
    public Mono<Location> guardar(Location punto) {
        return puntos.save(punto);
    }

    @Override
    public Mono<Location> buscarPorId(UUID id) {
        return puntos.findById(id);
    }

    @Override
    public Flux<Location> listar(PageParams pagina) {
        return puntos.findPagina(pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contar() {
        return puntos.countActivos();
    }

    @Override
    public Mono<Boolean> estaReferenciado(UUID id) {
        return delivery.existsByLocationId(id);
    }

    @Override
    public Mono<Void> borrar(UUID id) {
        return puntos.deleteById(id)
                .onErrorMap(
                        ex ->
                                ex instanceof DataIntegrityViolationException
                                        && (ex.getMessage().contains("fk_delivery_origin")
                                                || ex.getMessage()
                                                        .contains("fk_delivery_destination")),
                        ex -> new LocationInUseException(id));
    }
}
