package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.FiltroDeVehiculos;
import com.promethea.atlas.waypoint.fleet.application.VehicleStore;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.Collection;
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
    public Flux<Vehicle> listar(FiltroDeVehiculos filtro, PageParams pagina) {
        VehicleStatus status = filtro.status();
        return vehicleRepository
                .findFiltrados(
                        status == null ? null : status.name(),
                        filtro.placa(),
                        filtro.type(),
                        filtro.exento(),
                        filtro.hoy(),
                        pagina.size(),
                        pagina.desplazamiento())
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Long> contar(FiltroDeVehiculos filtro) {
        VehicleStatus status = filtro.status();
        return vehicleRepository.countFiltrados(
                status == null ? null : status.name(),
                filtro.placa(),
                filtro.type(),
                filtro.exento(),
                filtro.hoy());
    }

    @Override
    public Flux<VehiculoElegible> listarElegibles() {
        return vehicleRepository
                .findElegibles()
                .map(
                        fila ->
                                new VehiculoElegible(
                                        fila.id(),
                                        fila.plate(),
                                        fila.type(),
                                        fila.typeName(),
                                        fila.status().name(),
                                        fila.capacityKg(),
                                        fila.status().puedeRecibirEntregas()));
    }

    @Override
    public Flux<VehiculoConConductor> listarConConductor(Collection<UUID> ids) {
        // Un IN vacío no es SQL válido.
        if (ids.isEmpty()) {
            return Flux.empty();
        }
        return vehicleRepository
                .findConConductor(ids)
                .map(
                        fila ->
                                new VehiculoConConductor(
                                        fila.id(),
                                        fila.plate(),
                                        fila.capacityKg(),
                                        fila.status().puedeRecibirEntregas(),
                                        fila.driverName()));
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
