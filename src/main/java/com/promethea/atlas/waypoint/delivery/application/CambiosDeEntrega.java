package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

/**
 * Guarda un cambio de estado de una entrega y registra su evento en el outbox, en una sola
 * transacción (T01, G-WPT-046): si el evento no se puede registrar, el estado tampoco cambia.
 * {@code CicloDeEntregaService} lo usa en cada transición.
 */
@Service
public class CambiosDeEntrega {

    private final DeliveryStore entregas;
    private final DeliveryChangeNotifier notificador;

    public CambiosDeEntrega(DeliveryStore entregas, DeliveryChangeNotifier notificador) {
        this.entregas = entregas;
        this.notificador = notificador;
    }

    /** La entrega guardada, con su evento ya registrado. */
    @Transactional
    public Mono<Delivery> guardar(Delivery entrega) {
        return entregas.guardar(entrega)
                .flatMap(guardada -> notificador.cambio(guardada).thenReturn(guardada));
    }
}
