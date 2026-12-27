package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import reactor.core.publisher.Mono;

/** Puerto: la configuración de pico y placa guardada. */
public interface PicoYPlacaStore {

    Mono<ConfiguracionPicoYPlaca> leer();

    /** Reemplaza toda la configuración en una sola transacción. */
    Mono<Void> guardar(ConfiguracionPicoYPlaca configuracion);
}
