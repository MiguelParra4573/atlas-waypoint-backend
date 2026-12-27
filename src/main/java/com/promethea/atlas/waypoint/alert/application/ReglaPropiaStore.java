package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Puerto de escritura de las reglas propias y sus tipos de vehículo. */
public interface ReglaPropiaStore {

    /** La condición de una regla propia; vacío si no existe o es de fábrica. */
    Mono<AlertType> condicionDe(UUID id);

    /** La geocerca de una regla propia; vacío si no usa ninguna o no existe. */
    Mono<UUID> geocercaDe(UUID id);

    /**
     * Inserta la regla con sus tipos de vehículo, todo o nada. Falla con {@code
     * ReglaDeAlertaDuplicadaException} si otra regla propia de la condición ya tiene uno de ellos.
     */
    Mono<Void> crear(ReglaDeAlerta regla);

    /** Como {@link #crear}, sobre una regla propia; {@code false} si no existe. */
    Mono<Boolean> actualizar(ReglaDeAlerta regla);

    /** {@code false} si no existe o es de fábrica. */
    Mono<Boolean> borrar(UUID id);
}
