package com.promethea.atlas.waypoint.alert.infrastructure.outbox;

import com.promethea.atlas.waypoint.alert.application.AlertChangeNotifier;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.common.outbox.OutboxMensaje;
import com.promethea.atlas.waypoint.common.outbox.OutboxStore;
import java.util.Objects;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptador de {@link AlertChangeNotifier}: escribe una fila en {@code outbox}, con el {@code
 * vehicleId} como clave del mensaje. No publica: eso lo hace el relé, después del commit.
 */
@Component
public class AlertChangeNotifierOutbox implements AlertChangeNotifier {

    private final OutboxStore outbox;
    private final JsonMapper json;

    public AlertChangeNotifierOutbox(OutboxStore outbox, JsonMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public Mono<Void> cambio(Alert alerta) {
        return Mono.fromCallable(
                        () -> {
                            AlertaEvento evento = AlertaEvento.de(alerta);
                            return OutboxMensaje.nuevo(
                                    OutboxMensaje.ALERT,
                                    Objects.requireNonNull(alerta.id()),
                                    evento.eventType(),
                                    alerta.vehicleId().toString(),
                                    json.writeValueAsString(evento));
                        })
                .flatMap(outbox::registrar);
    }
}
