package com.promethea.atlas.waypoint.common.outbox;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Puerto de salida del relé: manda un mensaje al broker. */
public interface EnvioDeOutbox {

    /** Vacío cuando el broker confirmó el mensaje; el error tal cual si no. */
    Mono<Void> enviar(String topic, String clave, String payload, UUID eventId);
}
