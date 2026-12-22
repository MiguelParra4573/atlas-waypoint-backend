package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertNotActiveException;
import com.promethea.atlas.waypoint.alert.domain.AlertNotFoundException;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de P15: reconocer una alerta y consultar el panel y el histórico. Reconocer no es
 * resolver: deja constancia de quién la vio y la deja abierta; solo RESOLVED, que es del sistema,
 * libera la deduplicación de P14.
 */
@Service
public class AlertService {

    private final AlertStore alertas;
    private final Clock reloj;

    public AlertService(AlertStore alertas, Clock reloj) {
        this.alertas = alertas;
        this.reloj = reloj;
    }

    /**
     * Reconoce la alerta. El UPDATE condicionado decide quién gana; después se lee la fila para
     * devolver lo que quedó en la base.
     *
     * @throws AlertNotFoundException si no existe
     * @throws AlertNotActiveException si ya estaba reconocida o resuelta
     */
    public Mono<Alert> reconocer(UUID id, UUID usuario) {
        // Sin decidir G-WPT-022, G-WPT-023 y G-WPT-046: aquí iría el aviso del cambio.
        OffsetDateTime momento = OffsetDateTime.now(reloj);
        return alertas.reconocerSiActiva(id, usuario, momento)
                .flatMap(
                        cambio ->
                                alertas.buscar(id)
                                        .switchIfEmpty(
                                                Mono.error(() -> new AlertNotFoundException(id)))
                                        .flatMap(
                                                alerta ->
                                                        cambio
                                                                ? Mono.just(alerta)
                                                                : Mono.error(
                                                                        new AlertNotActiveException(
                                                                                id,
                                                                                alerta.status()))));
    }

    public Mono<PagedResult<Alert>> abiertas(PageParams pagina) {
        return Mono.zip(
                alertas.abiertas(pagina).collectList(),
                alertas.contarAbiertas(),
                (lista, total) -> new PagedResult<>(lista, pagina.page(), pagina.size(), total));
    }

    public Flux<Alert> historial(UUID vehicleId) {
        return alertas.historialDe(vehicleId);
    }

    /**
     * Cierra la alerta abierta de ese vehículo y tipo porque la condición cesó (G-WPT-037); lo
     * llama el motor de reglas. Vacío si no había ninguna abierta: cerrar dos veces no cambia nada.
     * Libera la deduplicación.
     */
    public Mono<Void> resolverAbierta(UUID vehicleId, AlertType type) {
        return alertas.buscarAbierta(vehicleId, type).flatMap(this::resolver);
    }

    /**
     * Cierra las alertas abiertas de una entrega: P13 lo llama al pasarla a {@code DELIVERED}
     * (G-WPT-037). Vacío si no había ninguna abierta.
     */
    public Mono<Void> resolverPorEntrega(UUID deliveryId) {
        return alertas.abiertasDeEntrega(deliveryId).concatMap(this::resolver).then();
    }

    private Mono<Void> resolver(Alert abierta) {
        return alertas.guardar(abierta.resuelta(OffsetDateTime.now(reloj))).then();
    }
}
