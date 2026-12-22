package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.AlertStore;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.common.PageParams;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Adaptador de {@link AlertStore} sobre {@link AlertRepository}. */
@Component
public class AlertStoreAdapter implements AlertStore {

    private final AlertRepository repositorio;

    public AlertStoreAdapter(AlertRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Alert> buscar(UUID id) {
        return repositorio.findById(id);
    }

    @Override
    public Mono<Boolean> reconocerSiActiva(UUID id, UUID usuario, OffsetDateTime momento) {
        return repositorio.reconocerSiActiva(id, usuario, momento).map(filas -> filas == 1);
    }

    @Override
    public Flux<Alert> abiertas(PageParams pagina) {
        return repositorio.findAbiertas(pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contarAbiertas() {
        return repositorio.contarAbiertas();
    }

    @Override
    public Flux<Alert> historialDe(UUID vehicleId) {
        return repositorio.findByVehicleIdOrderByTriggeredAtDesc(vehicleId);
    }
}
