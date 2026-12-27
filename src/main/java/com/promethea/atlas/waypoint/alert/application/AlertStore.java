package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.common.PageParams;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: las alertas guardadas, para la detección (P14) y el ciclo de la alerta (P15).
 * Lo implementa {@code AlertStoreAdapter}.
 */
public interface AlertStore {

    /** La alerta sin regla no {@code RESOLVED} de ese vehículo y tipo, o vacío. */
    Mono<Alert> buscarAbierta(UUID vehicleId, AlertType type);

    /** Las no {@code RESOLVED} de una regla propia de ese vehículo. */
    Flux<Alert> abiertasDeRegla(UUID vehicleId);

    /**
     * Anota en {@code lastSeenAt} que el episodio sigue; no toca una alerta ya resuelta, para no
     * reabrirla si el barrido la cerró entretanto.
     */
    Mono<Void> refrescar(UUID id, OffsetDateTime momento);

    /**
     * Como {@link #refrescar}, y sube la medida del motivo si {@code medida} es mayor y se tomó
     * frente al mismo {@code limite}; nunca la baja ni se la pone a una alerta que no la tenía.
     */
    Mono<Void> refrescarSubiendoMedida(
            UUID id, OffsetDateTime momento, double medida, double limite);

    /**
     * Pasa a {@code RESOLVED} todas las abiertas del vehículo en un solo UPDATE, sin pisar un
     * reconocimiento simultáneo, y devuelve las que cambió.
     */
    Flux<Alert> resolverDeVehiculo(UUID vehicleId, OffsetDateTime momento);

    /**
     * Pasa a {@code RESOLVED} en un solo UPDATE, sin pisar un reconocimiento simultáneo, y la
     * devuelve; vacío si no existe o ya estaba resuelta.
     */
    Mono<Alert> resolverSiAbierta(UUID id, OffsetDateTime momento);

    /**
     * La alerta guardada, con id y fechas. Si es nueva y ya hay una abierta del mismo vehículo,
     * tipo y regla, falla con {@code DuplicateKeyException} (índice único parcial).
     */
    Mono<Alert> guardar(Alert alerta);

    /** La alerta, o vacío si no existe. */
    Mono<Alert> buscar(UUID id);

    /**
     * {@code true} si la alerta estaba {@code ACTIVE} y quedó {@code ACKNOWLEDGED}; {@code false}
     * si no estaba {@code ACTIVE} o no existe. Lo decide la base en un solo UPDATE.
     */
    Mono<Boolean> reconocerSiActiva(UUID id, UUID usuario, OffsetDateTime momento);

    /**
     * Reconoce en un solo UPDATE las que sigan {@code ACTIVE} y devuelve las que cambió; las demás
     * quedan como estaban.
     */
    Flux<Alert> reconocerActivas(Collection<UUID> ids, UUID usuario, OffsetDateTime momento);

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
