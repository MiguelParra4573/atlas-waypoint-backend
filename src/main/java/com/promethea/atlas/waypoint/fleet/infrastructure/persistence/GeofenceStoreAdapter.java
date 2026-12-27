package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.GeofenceStore;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateGeofenceNameException;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class GeofenceStoreAdapter implements GeofenceStore {

    private final GeofenceRepository geofenceRepository;
    private final VehicleGeofenceRepository asignaciones;

    public GeofenceStoreAdapter(
            GeofenceRepository geofenceRepository, VehicleGeofenceRepository asignaciones) {
        this.geofenceRepository = geofenceRepository;
        this.asignaciones = asignaciones;
    }

    @Override
    public Mono<Geofence> guardar(Geofence geocerca) {
        return geofenceRepository
                .save(geocerca)
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicateGeofenceNameException(geocerca.name()));
    }

    @Override
    public Mono<Geofence> buscarPorId(UUID id) {
        return geofenceRepository.findById(id);
    }

    @Override
    public Mono<Boolean> existeNombre(String name) {
        return geofenceRepository.existsByName(name);
    }

    @Override
    public Mono<Boolean> existeNombreDeOtra(String name, UUID id) {
        return geofenceRepository.existsByNameAndIdNot(name, id);
    }

    @Override
    public Mono<Void> desasignar(UUID vehicleId, UUID geofenceId) {
        return asignaciones.desasignar(vehicleId, geofenceId).then();
    }

    @Override
    public Flux<Geofence> listar(PageParams pagina, @Nullable GeofencePurpose proposito) {
        return proposito == null
                ? geofenceRepository.findPagina(pagina.size(), pagina.desplazamiento())
                : geofenceRepository.findPaginaPorProposito(
                        proposito.name(), pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contar(@Nullable GeofencePurpose proposito) {
        return proposito == null
                ? geofenceRepository.count()
                : geofenceRepository.countByPurpose(proposito);
    }

    @Override
    public Mono<Void> asignar(UUID vehicleId, UUID geofenceId) {
        return asignaciones.asignar(vehicleId, geofenceId).then();
    }
}
