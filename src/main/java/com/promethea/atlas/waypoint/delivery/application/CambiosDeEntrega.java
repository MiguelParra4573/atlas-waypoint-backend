package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.util.Set;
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

    public CambiosDeEntrega(
            DeliveryStore entregas, DeliveryChangeNotifier notificador, AlertasDeEntrega alertas) {
        this.entregas = entregas;
        this.notificador = notificador;
        this.alertas = alertas;
    }

    /**
     * Guarda el nuevo estado solo si la entrega sigue en uno de {@code previos} y, únicamente
     * entonces, registra el evento. Devuelve {@code false}, sin evento, si otra transición ganó la
     * carrera y no se escribió nada.
     *
     * <p>Al pasar a {@code DELIVERED} cierra además las alertas abiertas de la entrega (G-WPT-037),
     * dentro de la misma transacción.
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
                                                .thenReturn(Boolean.TRUE)
                                        : Mono.just(Boolean.FALSE));
    }

    private Mono<Void> alAterrizar(Delivery nueva) {
        return nueva.status() == DeliveryStatus.DELIVERED ? alertas.entregada(nueva) : Mono.empty();
    }
}
