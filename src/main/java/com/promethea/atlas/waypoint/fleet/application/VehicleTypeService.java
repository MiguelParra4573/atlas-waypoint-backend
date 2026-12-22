package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import com.promethea.atlas.waypoint.fleet.domain.VehicleTypeInUseException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleTypeNotFoundException;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class VehicleTypeService {

    private final VehicleTypeStore tipos;
    private final VehicleStore vehiculos;

    public VehicleTypeService(VehicleTypeStore tipos, VehicleStore vehiculos) {
        this.tipos = tipos;
        this.vehiculos = vehiculos;
    }

    public Mono<VehicleType> crear(String code, String name) {
        return Mono.defer(() -> tipos.crear(VehicleType.nuevo(code, name)));
    }

    public Mono<VehicleType> editar(String code, String name) {
        return buscar(code).flatMap(tipo -> tipos.actualizar(tipo.renombrado(name)));
    }

    /**
     * Da de baja o reactiva. Idempotente. Dar de baja un tipo con vehículos sin retirar es 409; los
     * retirados no cuentan.
     */
    public Mono<VehicleType> cambiarActividad(String code, boolean active) {
        return buscar(code)
                .flatMap(
                        tipo -> {
                            if (tipo.active() == active) {
                                return Mono.just(tipo);
                            }
                            if (active) {
                                return tipos.actualizar(tipo.conActividad(true));
                            }
                            return vehiculos
                                    .existenNoRetiradosDeTipo(code)
                                    .flatMap(
                                            enUso ->
                                                    enUso
                                                            ? Mono.<VehicleType>error(
                                                                    () ->
                                                                            new VehicleTypeInUseException(
                                                                                    code))
                                                            : tipos.actualizar(
                                                                    tipo.conActividad(false)));
                        });
    }

    public Mono<PagedResult<VehicleType>> listar(PageParams pagina, @Nullable Boolean active) {
        return Mono.zip(
                tipos.listar(pagina, active).collectList(),
                tipos.contar(active),
                (lista, total) -> new PagedResult<>(lista, pagina.page(), pagina.size(), total));
    }

    private Mono<VehicleType> buscar(String code) {
        return tipos.buscar(code)
                .switchIfEmpty(Mono.error(() -> new VehicleTypeNotFoundException(code)));
    }
}
