package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertNotActiveException;
import com.promethea.atlas.waypoint.alert.domain.AlertNotFoundException;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de P15: crear, reconocer y resolver una alerta, y consultar el panel y el histórico.
 * Reconocer no es resolver: deja constancia de quién la vio y la deja abierta; solo RESOLVED, que
 * es del sistema, libera la deduplicación de P14.
 *
 * <p>Cada cambio de estado escribe su evento en el outbox dentro de la misma transacción (T01,
 * G-WPT-046): si el aviso falla, el cambio tampoco persiste.
 */
@Service
public class AlertService {

    private final AlertStore alertas;
    private final AlertChangeNotifier notificador;
    private final Clock reloj;

    public AlertService(AlertStore alertas, AlertChangeNotifier notificador, Clock reloj) {
        this.alertas = alertas;
        this.notificador = notificador;
        this.reloj = reloj;
    }

    /**
     * Guarda la alerta nueva y registra su evento, en una sola transacción. Si ya hay una abierta
     * del mismo vehículo y tipo, falla con {@code DuplicateKeyException} y no queda nada.
     */
    @Transactional
    public Mono<Alert> crear(Alert nueva) {
        return alertas.guardar(nueva).flatMap(this::avisar);
    }

    /**
     * Pasa la alerta a RESOLVED y registra el evento. Si ya estaba resuelta, la devuelve sin
     * cambios ni evento: así dos cierres seguidos no duplican el aviso.
     *
     * @throws AlertNotFoundException si no existe
     */
    @Transactional
    public Mono<Alert> resolver(UUID id) {
        return alertas.buscar(id)
                .switchIfEmpty(Mono.error(() -> new AlertNotFoundException(id)))
                .flatMap(
                        alerta ->
                                alerta.status() == AlertStatus.RESOLVED
                                        ? Mono.just(alerta)
                                        : alertas.guardar(
                                                        alerta.resuelta(OffsetDateTime.now(reloj)))
                                                .flatMap(this::avisar));
    }

    private Mono<Alert> avisar(Alert alerta) {
        return notificador.cambio(alerta).thenReturn(alerta);
    }

    /**
     * Reconoce la alerta. El UPDATE condicionado decide quién gana; después se lee la fila para
     * devolver lo que quedó en la base.
     *
     * @throws AlertNotFoundException si no existe
     * @throws AlertNotActiveException si ya estaba reconocida o resuelta
     */
    @Transactional
    public Mono<Alert> reconocer(UUID id, UUID usuario) {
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
                                                                ? avisar(alerta)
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
}
