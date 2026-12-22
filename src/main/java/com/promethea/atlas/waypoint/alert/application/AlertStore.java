package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Puerto de salida: las alertas guardadas. Lo implementa {@code AlertStoreAdapter}. */
public interface AlertStore {

    /** La alerta no {@code RESOLVED} de ese vehículo y tipo, o vacío. */
    Mono<Alert> buscarAbierta(UUID vehicleId, AlertType type);

    /**
     * La alerta guardada, con id y fechas. Si es nueva y ya hay una abierta del mismo vehículo y
     * tipo, falla con {@code DuplicateKeyException} (índice único parcial).
     */
    Mono<Alert> guardar(Alert alerta);
}
