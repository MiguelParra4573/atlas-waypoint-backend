package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.VehicleStore;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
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
    public Flux<Vehicle> listarOperativos(PageParams pagina) {
        return vehicleRepository
                .findOperativos(pagina.size(), pagina.desplazamiento())
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Boolean> cambiarEstadoSi(UUID id, VehicleStatus esperado, VehicleStatus nuevo) {
        return vehicleRepository
                .actualizarEstadoSiEstaba(id, esperado.name(), nuevo.name())
                .map(filas -> filas > 0);
    }

    @Override
    public Mono<Long> contarOperativos() {
        return vehicleRepository.countOperativos();
    }
}
