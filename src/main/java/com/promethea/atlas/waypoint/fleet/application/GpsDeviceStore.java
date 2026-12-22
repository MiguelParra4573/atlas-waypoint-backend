package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface GpsDeviceStore {

    /**
     * Inserta o actualiza. Falla con {@code DuplicateImeiException} si el IMEI existe y con {@code
     * VehicleAlreadyHasDeviceException} si el vehículo ya tiene otro dispositivo activo.
     */
    Mono<GpsDevice> guardar(GpsDevice dispositivo);

    Mono<GpsDevice> buscarPorId(UUID id);

    /** Página por IMEI; los filtros nulos no filtran. */
    Flux<GpsDevice> listar(@Nullable UUID vehicleId, @Nullable Boolean active, PageParams pagina);

    Mono<Long> contar(@Nullable UUID vehicleId, @Nullable Boolean active);

    /** Si el vehículo tiene un dispositivo activo distinto de {@code excluido}. */
    Mono<Boolean> vehiculoTieneOtroActivo(UUID vehicleId, UUID excluido);

    /** Deja sin vehículo a los dispositivos del vehículo (al retirarlo). */
    Mono<Void> liberarDeVehiculo(UUID vehicleId);
}
