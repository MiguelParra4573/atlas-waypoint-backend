package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de lectura de {@code alert_rule_config} y de edición de las reglas de fábrica; las propias
 * se escriben por {@link ReglaPropiaStore}.
 */
public interface ReglaDeAlertaStore {

    /** Las de fábrica y las propias, estas por nombre. */
    Flux<ReglaDeAlerta> listar();

    /** Reemplaza la regla de fábrica de ese tipo y devuelve lo guardado. */
    Mono<ReglaDeAlerta> guardar(ReglaDeAlerta regla);
}
