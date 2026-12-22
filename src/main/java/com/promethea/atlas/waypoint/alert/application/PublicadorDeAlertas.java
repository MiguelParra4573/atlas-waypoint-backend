package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import reactor.core.publisher.Mono;

/** Puerto de salida: avisa que se creó una alerta. Lo implementa el publicador de Kafka. */
public interface PublicadorDeAlertas {

    /** Vacío cuando Kafka confirmó el mensaje; el error tal cual si no. */
    Mono<Void> publicar(Alert alerta);
}
