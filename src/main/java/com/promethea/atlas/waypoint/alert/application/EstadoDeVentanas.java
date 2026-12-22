package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: el estado por vehículo de las reglas con ventana, {@code SPEEDING} y {@code
 * LONG_STOP}. Vive en Redis y no en memoria, para que un reinicio no reinicie las ventanas.
 */
public interface EstadoDeVentanas {

    /** Cuántas lecturas seguidas sobre el límite lleva el vehículo, contando esta. */
    Mono<Long> sumarExceso(UUID vehicleId);

    /** Desde cuándo está detenido; si no había marca, la guarda con {@code ahora} y la devuelve. */
    Mono<OffsetDateTime> inicioDeParada(UUID vehicleId, OffsetDateTime ahora);

    /** Vacío cuando borró el contador o la marca de ese tipo. */
    Mono<Void> reiniciar(UUID vehicleId, AlertType type);
}
