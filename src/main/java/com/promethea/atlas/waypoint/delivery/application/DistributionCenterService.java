package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenterNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DuplicateNameException;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class DistributionCenterService {

    private final DistributionCenterStore centros;

    public DistributionCenterService(DistributionCenterStore centros) {
        this.centros = centros;
    }

    public Mono<DistributionCenter> crear(
            String name, BigDecimal lat, BigDecimal lon, @Nullable String address) {
        String nombre = name.strip();
        return nombreLibre(nombre, null)
                .then(
                        Mono.defer(
                                () ->
                                        centros.guardar(
                                                DistributionCenter.nuevo(
                                                        nombre, lat, lon, limpiar(address)))));
    }

    public Mono<DistributionCenter> editar(
            UUID id, String name, BigDecimal lat, BigDecimal lon, @Nullable String address) {
        String nombre = name.strip();
        return existente(id)
                .flatMap(
                        centro ->
                                nombreLibre(nombre, id)
                                        .then(
                                                Mono.defer(
                                                        () ->
                                                                centros.guardar(
                                                                        centro.conDatos(
                                                                                nombre,
                                                                                lat,
                                                                                lon,
                                                                                limpiar(
                                                                                        address))))));
    }

    /** Dar de baja y reactivar son idempotentes: repetir el mismo valor no cambia nada. */
    public Mono<DistributionCenter> cambiarActivo(UUID id, boolean activo) {
        return existente(id)
                .flatMap(
                        centro ->
                                centro.active() == activo
                                        ? Mono.just(centro)
                                        : centros.guardar(centro.conActivo(activo)));
    }

    public Mono<PagedResult<DistributionCenter>> listar(
            @Nullable Boolean activo, PageParams pagina) {
        return ListadoDeCatalogo.pagina(activo, pagina, centros::listar, centros::contar);
    }

    private Mono<DistributionCenter> existente(UUID id) {
        return centros.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new DistributionCenterNotFoundException(id)));
    }

    private Mono<Void> nombreLibre(String nombre, @Nullable UUID excepto) {
        return centros.existeNombre(nombre, excepto)
                .flatMap(
                        existe ->
                                existe
                                        ? Mono.<Void>error(
                                                new DuplicateNameException(
                                                        "un centro de distribución", nombre))
                                        : Mono.<Void>empty());
    }

    private static @Nullable String limpiar(@Nullable String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        return address.strip();
    }
}
