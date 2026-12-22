package com.promethea.atlas.waypoint.delivery.infrastructure.outbox;

import com.promethea.atlas.waypoint.common.outbox.OutboxMensaje;
import com.promethea.atlas.waypoint.common.outbox.OutboxStore;
import com.promethea.atlas.waypoint.delivery.application.DeliveryChangeNotifier;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.util.Objects;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptador de {@link DeliveryChangeNotifier}: escribe una fila en {@code outbox}. La clave del
 * mensaje es el {@code vehicleId}, o el id de la entrega si todavía no tiene vehículo.
 */
@Component
public class DeliveryChangeNotifierOutbox implements DeliveryChangeNotifier {

    private final OutboxStore outbox;
    private final JsonMapper json;

    public DeliveryChangeNotifierOutbox(OutboxStore outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public Mono<Void> cambio(Delivery entrega) {
        return Mono.fromCallable(
                        () -> {
                            EntregaEvento evento = EntregaEvento.de(entrega);
                            return OutboxMensaje.nuevo(
                                    OutboxMensaje.DELIVERY,
                                    evento.id(),
                                    EntregaEvento.TIPO,
                                    Objects.toString(entrega.vehicleId(), evento.id().toString()),
                                    json.writeValueAsString(evento));
                        })
                .flatMap(outbox::registrar);
    }
}
