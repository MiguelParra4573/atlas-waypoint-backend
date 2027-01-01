package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/**
 * Guarda una transición de estado de una entrega y registra su evento en el outbox, en una sola
 * transacción (T01, G-WPT-046): si el evento no se puede registrar, el estado tampoco cambia.
 * {@code CicloDeEntregaService} lo usa en cada transición.
 */
@Service
public class CambiosDeEntrega {

    private final DeliveryStore entregas;
    private final DeliveryChangeNotifier notificador;
    private final AlertasDeEntrega alertas;
    private final EstadoDelVehiculo vehiculos;

    public CambiosDeEntrega(
            DeliveryStore entregas,
            DeliveryChangeNotifier notificador,
            AlertasDeEntrega alertas,
            EstadoDelVehiculo vehiculos) {
        this.entregas = entregas;
        this.notificador = notificador;
        this.alertas = alertas;
        this.vehiculos = vehiculos;
    }

    /**
     * Guarda el nuevo estado solo si la entrega sigue en uno de {@code previos} y, únicamente
     * entonces, registra el evento. Devuelve {@code false}, sin evento, si otra transición ganó la
     * carrera y no se escribió nada.
     *
     * <p>Al pasar a un estado terminal ({@code DELIVERED} o {@code NOT_DELIVERED}) cierra además
     * las alertas abiertas de la entrega (G-WPT-037), dentro de la misma transacción. También mueve
     * el vehículo (G-WPT-016): IN_TRANSIT lo pasa de IDLE a ACTIVE y un estado terminal lo devuelve
     * a IDLE si no le queda otra entrega en curso; DELAYED no lo toca.
     */
    @Transactional
    public Mono<Boolean> transicionar(Delivery nueva, Set<DeliveryStatus> previos) {
        return entregas.transicionar(nueva, previos)
                .flatMap(
                        cambio ->
                                cambio
                                        ? notificador
                                                .cambio(nueva)
                                                .then(Mono.defer(() -> alAterrizar(nueva)))
                                                .then(Mono.defer(() -> alMoverVehiculo(nueva)))
                                                .thenReturn(Boolean.TRUE)
                                        : Mono.just(Boolean.FALSE));
    }

    private Mono<Void> alAterrizar(Delivery nueva) {
        return nueva.status().terminal() ? alertas.cerrada(nueva) : Mono.empty();
    }

    private Mono<Void> alMoverVehiculo(Delivery nueva) {
        UUID vehiculo = nueva.vehicleId();
        if (vehiculo == null) {
            return Mono.empty();
        }
        return switch (nueva.status()) {
            case IN_TRANSIT -> vehiculos.activarSiLibre(vehiculo).then();
            case DELIVERED, NOT_DELIVERED ->
                    entregas.activasDelVehiculo(vehiculo)
                            .filter(
                                    otra ->
                                            otra.status() == DeliveryStatus.IN_TRANSIT
                                                    || otra.status() == DeliveryStatus.DELAYED)
                            .hasElements()
                            .flatMap(
                                    quedan ->
                                            quedan
                                                    ? Mono.<Void>empty()
                                                    : vehiculos.liberarSiActivo(vehiculo).then());
            case PENDING, DELAYED -> Mono.empty();
        };
    }
}
