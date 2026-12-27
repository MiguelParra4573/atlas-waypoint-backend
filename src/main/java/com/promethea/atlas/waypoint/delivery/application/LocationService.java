package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.LocationInUseException;
import com.promethea.atlas.waypoint.delivery.domain.LocationNotFoundException;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class LocationService {

    static final int RADIO_POR_DEFECTO = 100;

    private final LocationStore puntos;

    public LocationService(LocationStore puntos) {
        this.puntos = puntos;
    }

    public Mono<Location> crear(
            String name, BigDecimal lat, BigDecimal lon, @Nullable Integer radiusM) {
        int radio = radiusM != null ? radiusM : RADIO_POR_DEFECTO;
        Location punto = Location.nueva(name, lat, lon, radio);
        return puntos.guardar(punto);
    }

    public Mono<PagedResult<Location>> listar(@Nullable Boolean activo, PageParams pagina) {
        return Mono.zip(puntos.listar(activo, pagina).collectList(), puntos.contar(activo))
                .map(
                        tuple ->
                                new PagedResult<>(
                                        tuple.getT1(),
                                        pagina.page(),
                                        pagina.size(),
                                        tuple.getT2()));
    }

    public Mono<Location> desactivar(UUID id) {
        return puntos.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new LocationNotFoundException(id)))
                .flatMap(
                        punto -> {
                            if (!punto.active()) {
                                return Mono.just(punto);
                            } else {
                                return puntos.guardar(punto.desactivada());
                            }
                        });
    }

    public Mono<Void> borrar(UUID id) {
        return puntos.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new LocationNotFoundException(id)))
                .flatMap(
                        punto ->
                                puntos.estaReferenciado(id)
                                        .flatMap(
                                                referenciado -> {
                                                    if (referenciado) {
                                                        return Mono.error(
                                                                () ->
                                                                        new LocationInUseException(
                                                                                id, punto.name()));
                                                    } else {
                                                        return puntos.borrar(id);
                                                    }
                                                }));
    }
}
