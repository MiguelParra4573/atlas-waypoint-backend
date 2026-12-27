package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.VehicleStore;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class VehicleStoreAdapter implements VehicleStore {

    private final VehicleRepository vehicleRepository;

    public VehicleStoreAdapter(VehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    @Override
    public Mono<Boolean> bloquearOperativo(UUID id) {
        return vehicleRepository.bloquearOperativo(id).hasElement();
    }

    @Override
    public Mono<Vehicle> guardar(Vehicle vehiculo) {
        VehicleRow vehicleRow = VehicleMapper.aFila(vehiculo);
        return vehicleRepository
                .save(vehicleRow)
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicatePlateException(vehicleRow.plate()))
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Vehicle> buscarPorId(UUID id) {
        return vehicleRepository.findById(id).map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Boolean> existePlaca(String plate) {
        return vehicleRepository.existsByPlate(plate);
    }

    @Override
    public Mono<Boolean> existePlacaDeOtro(String plate, UUID id) {
        return vehicleRepository.existsByPlateAndIdNot(plate, id);
    }

    @Override
    public Flux<Vehicle> listar(
            @Nullable VehicleStatus status, @Nullable String q, PageParams pagina) {
        return vehicleRepository
                .findFiltrados(
                        status == null ? null : status.name(),
                        q,
                        pagina.size(),
                        pagina.desplazamiento())
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Long> contar(@Nullable VehicleStatus status, @Nullable String q) {
        return vehicleRepository.countFiltrados(status == null ? null : status.name(), q);
    }

    @Override
    public Flux<Vehicle> listarOperativos() {
        return vehicleRepository
                .findByStatusNotOrderByPlate(VehicleStatus.DECOMMISSIONED)
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Boolean> existenNoRetiradosDeTipo(String code) {
        return vehicleRepository.existsByTypeAndStatusNot(code, VehicleStatus.DECOMMISSIONED);
    }

    @Override
    public Flux<Vehicle> listarAsignadosAGeocerca(UUID geofenceId, PageParams pagina) {
        return vehicleRepository
                .findAsignadosAGeocerca(geofenceId, pagina.size(), pagina.desplazamiento())
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Long> contarAsignadosAGeocerca(UUID geofenceId) {
        return vehicleRepository.countAsignadosAGeocerca(geofenceId);
    }

    @Override
    public Mono<Boolean> cambiarEstadoSi(UUID id, VehicleStatus esperado, VehicleStatus nuevo) {
        return vehicleRepository
                .actualizarEstadoSiEstaba(id, esperado.name(), nuevo.name())
                .map(filas -> filas > 0);
    }
}
