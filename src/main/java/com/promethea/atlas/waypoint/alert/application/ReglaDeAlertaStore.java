package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de la tabla {@code alert_rule_config}: un registro por tipo, sembrado por la migración.
 */
public interface ReglaDeAlertaStore {

    /** Las cinco reglas. */
    Flux<ReglaDeAlerta> listar();

    /** Reemplaza la regla de ese tipo y devuelve lo guardado. */
    Mono<ReglaDeAlerta> guardar(ReglaDeAlerta regla);
}
