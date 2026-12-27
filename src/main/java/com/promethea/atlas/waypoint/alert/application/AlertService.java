package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertNotActiveException;
import com.promethea.atlas.waypoint.alert.domain.AlertNotFoundException;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.common.observabilidad.NombresDeMetricas;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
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
    private final DatosDeVehiculos vehiculos;
    private final Clock reloj;
    private final MeterRegistry metricas;

    public AlertService(
            AlertStore alertas,
            AlertChangeNotifier notificador,
            DatosDeVehiculos vehiculos,
            Clock reloj,
            MeterRegistry metricas) {
        this.alertas = alertas;
        this.notificador = notificador;
        this.vehiculos = vehiculos;
        this.reloj = reloj;
        this.metricas = metricas;
    }

    /**
     * Guarda la alerta nueva y registra su evento, en una sola transacción. Si ya hay una abierta
     * del mismo vehículo y tipo, falla con {@code DuplicateKeyException} y no queda nada. Vacío,
     * sin escribir, si el vehículo está dado de baja.
     *
     * <p>El bloqueo de la fila del vehículo ordena esta creación con una baja simultánea: o la baja
     * va primero y aquí ya no se crea, o espera a esta transacción y cierra la alerta creada.
     */
    @Transactional
    public Mono<Alert> crear(Alert nueva) {
        return vehiculos
                .bloquearOperativo(nueva.vehicleId())
                .filter(operativo -> operativo)
                .flatMap(operativo -> alertas.guardar(nueva))
                .flatMap(this::avisar)
                .doOnNext(this::contarCreada);
    }

    private void contarCreada(Alert alerta) {
        metricas.counter(NombresDeMetricas.ALERTAS_CREADAS, "tipo", alerta.type().name())
                .increment();
    }

    /**
     * Pasa la alerta a RESOLVED y registra el evento. Si ya estaba resuelta, la devuelve sin
     * cambios ni evento: así dos cierres, aun simultáneos, no duplican el aviso.
     *
     * @throws AlertNotFoundException si no existe
     */
    @Transactional
    public Mono<Alert> resolver(UUID id) {
        return cerrar(id).switchIfEmpty(Mono.defer(() -> existente(id)));
    }

    private Mono<Alert> existente(UUID id) {
        return alertas.buscar(id).switchIfEmpty(Mono.error(() -> new AlertNotFoundException(id)));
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

    /**
     * Reconoce en una sola transacción las que sigan activas, con un evento por cada una. De dos
     * usuarios a la vez, cada alerta la gana uno y el otro la recibe como omitida.
     */
    @Transactional
    public Mono<ReconocimientoMultiple> reconocerVarias(List<UUID> ids, UUID usuario) {
        List<UUID> pedidas = ids.stream().distinct().toList();
        // Primero se leen todas: el aviso usa la misma conexión que el UPDATE que las devuelve.
        return alertas.reconocerActivas(pedidas, usuario, OffsetDateTime.now(reloj))
                .collectList()
                .flatMapMany(Flux::fromIterable)
                .concatMap(this::avisar)
                .map(alerta -> Objects.requireNonNull(alerta.id()))
                .collect(Collectors.toSet())
                .map(cambiadas -> ReconocimientoMultiple.de(pedidas, cambiadas));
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
     * Libera la deduplicación y registra el evento en el outbox, en la misma transacción.
     */
    @Transactional
    public Mono<Void> resolverAbierta(UUID vehicleId, AlertType type) {
        return alertas.buscarAbierta(vehicleId, type)
                .flatMap(abierta -> cerrar(Objects.requireNonNull(abierta.id())))
                .then();
    }

    /**
     * Cierra las alertas abiertas de una entrega: P13 lo llama al pasarla a {@code DELIVERED}
     * (G-WPT-037). Vacío si no había ninguna abierta. Una transacción por llamada, con un evento
     * por alerta cerrada.
     */
    @Transactional
    public Mono<Void> resolverPorEntrega(UUID deliveryId) {
        return alertas.abiertasDeEntrega(deliveryId)
                .concatMap(abierta -> cerrar(Objects.requireNonNull(abierta.id())))
                .then();
    }

    /**
     * Cierra todas las alertas abiertas de un vehículo que se da de baja, con un evento por cada
     * una. Se llama dentro de la transacción de la baja: si algo falla no queda ni una ni otra.
     */
    @Transactional
    public Mono<Void> resolverPorBaja(UUID vehicleId) {
        // Primero se leen todas: el aviso usa la misma conexión que el UPDATE que las devuelve.
        return alertas.resolverDeVehiculo(vehicleId, OffsetDateTime.now(reloj))
                .collectList()
                .flatMapMany(Flux::fromIterable)
                .concatMap(this::avisar)
                .then();
    }

    /** Vacío, sin evento, si otro la cerró antes. */
    private Mono<Alert> cerrar(UUID id) {
        return alertas.resolverSiAbierta(id, OffsetDateTime.now(reloj)).flatMap(this::avisar);
    }
}
