package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.common.PageParams;
import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: las alertas guardadas, para la detección (P14) y el ciclo de la alerta (P15).
 * Lo implementa {@code AlertStoreAdapter}.
 */
public interface AlertStore {

    /** La alerta no {@code RESOLVED} de ese vehículo y tipo, o vacío. */
    Mono<Alert> buscarAbierta(UUID vehicleId, AlertType type);

    /**
     * La alerta guardada, con id y fechas. Si es nueva y ya hay una abierta del mismo vehículo y
     * tipo, falla con {@code DuplicateKeyException} (índice único parcial).
     */
    Mono<Alert> guardar(Alert alerta);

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

    /** Las no {@code RESOLVED} de ese tipo, de cualquier vehículo. */
    Flux<Alert> abiertasDeTipo(AlertType type);

    /** Las no {@code RESOLVED} de esa entrega: las {@code DELIVERY_DELAYED} que siguen abiertas. */
    Flux<Alert> abiertasDeEntrega(UUID deliveryId);
}
