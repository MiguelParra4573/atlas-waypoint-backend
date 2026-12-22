package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.common.PageParams;
import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Puerto de salida de P15: lo que el caso de uso necesita de la tabla {@code alert}. */
public interface AlertStore {

    /** La alerta, o vacío si no existe. */
    Mono<Alert> buscar(UUID id);

    /**
     * {@code true} si la alerta estaba {@code ACTIVE} y quedó {@code ACKNOWLEDGED}; {@code false}
     * si no estaba {@code ACTIVE} o no existe. Lo decide la base en un solo UPDATE.
     */
    Mono<Boolean> reconocerSiActiva(UUID id, UUID usuario, OffsetDateTime momento);

    /** Las no resueltas, por {@code triggered_at} descendente, una página. */
    Flux<Alert> abiertas(PageParams pagina);

    Mono<Long> contarAbiertas();

    /** Todas las del vehículo, abiertas y cerradas, por {@code triggered_at} descendente. */
    Flux<Alert> historialDe(UUID vehicleId);
}
