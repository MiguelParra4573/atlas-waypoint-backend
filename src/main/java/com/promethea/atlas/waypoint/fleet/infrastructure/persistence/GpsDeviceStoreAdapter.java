package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.GpsDeviceStore;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateImeiException;
import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import com.promethea.atlas.waypoint.fleet.domain.VehicleAlreadyHasDeviceException;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class GpsDeviceStoreAdapter implements GpsDeviceStore {

    private static final String INDICE_VEHICULO = "uk_gps_device_vehicle_activo";

    private final GpsDeviceRepository repository;

    public GpsDeviceStoreAdapter(GpsDeviceRepository repository) {
        this.repository = repository;
    }

    @Override
    public Mono<GpsDevice> guardar(GpsDevice dispositivo) {
        return repository
                .save(dispositivo)
                .onErrorMap(DuplicateKeyException.class, e -> aNegocio(e, dispositivo));
    }

    /** Dos índices únicos pueden saltar: el del IMEI y el del vehículo con dispositivo activo. */
    private static RuntimeException aNegocio(DuplicateKeyException e, GpsDevice dispositivo) {
        String detalle = Objects.requireNonNullElse(e.getMessage(), "");
        UUID vehiculo = dispositivo.vehicleId();
        if (vehiculo != null && detalle.contains(INDICE_VEHICULO)) {
            return new VehicleAlreadyHasDeviceException(vehiculo);
        }
        return new DuplicateImeiException(dispositivo.imei());
    }

    @Override
    public Mono<GpsDevice> buscarPorId(UUID id) {
        return repository.findById(id);
    }

    @Override
    public Flux<GpsDevice> listar(
            @Nullable UUID vehicleId, @Nullable Boolean active, PageParams pagina) {
        return repository.findPagina(vehicleId, active, pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contar(@Nullable UUID vehicleId, @Nullable Boolean active) {
        return repository.contar(vehicleId, active);
    }

    @Override
    public Mono<Boolean> vehiculoTieneOtroActivo(UUID vehicleId, UUID excluido) {
        return repository.existsByVehicleIdAndActiveTrueAndIdNot(vehicleId, excluido);
    }

    @Override
    public Mono<Void> liberarDeVehiculo(UUID vehicleId) {
        return repository.liberarDeVehiculo(vehicleId).then();
    }
}
