package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.AlertStore;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link AlertStore} sobre {@link AlertRepository}. La {@code DuplicateKeyException}
 * del índice único parcial sale tal cual: el caso de uso la atrapa.
 */
@Component
public class AlertStoreAdapter implements AlertStore {

    private final AlertRepository repositorio;

    public AlertStoreAdapter(AlertRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<Alert> buscarAbierta(UUID vehicleId, AlertType type) {
        return repositorio.findAbierta(vehicleId, type);
    }

    @Override
    public Mono<Alert> guardar(Alert alerta) {
        return repositorio.save(alerta);
    }
}
