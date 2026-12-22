package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import reactor.core.publisher.Mono;

/**
 * Una regla de alerta: una clase por regla, sin motor de reglas externo (estrategia). {@link
 * DeteccionDeAlertas} recibe todas las que Spring encuentre.
 */
public interface AlertRule {

    /** El tipo que esta regla detecta. */
    AlertType tipo();

    /**
     * Una {@link Candidata} si la condición se cumple; vacío si no, o si la regla no se puede
     * evaluar por un umbral sin decidir. Un fallo de Redis o de la base sale tal cual.
     */
    Mono<Candidata> evaluar(PosicionEvaluada posicion);

    /**
     * {@code true} si con esta posición la condición de la regla ya no se cumple y la alerta
     * abierta de este tipo debe cerrarse (G-WPT-037). Cada regla declara su cese: una lectura bajo
     * el límite, volver dentro de la geocerca, moverse, o llegar cualquier posición tras la falta
     * de señal. {@code DELIVERY_DELAYED} no cesa por posición: la cierra la entrega al pasar a
     * {@code DELIVERED}. Falso también cuando la regla no se puede evaluar: sin dato no se cierra
     * nada.
     */
    Mono<Boolean> cesa(PosicionEvaluada posicion);
}
