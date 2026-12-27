package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Instant;
import reactor.core.publisher.Mono;

/**
 * La condición de las reglas propias que no tienen regla de fábrica: una clase por tipo
 * (estrategia). A diferencia de {@link AlertRule}, puede haber varias reglas del mismo tipo sobre
 * un vehículo y cada una decide por separado.
 */
public interface CondicionDeRegla {

    /** Lo que una posición dice sobre la alerta de una regla. */
    enum Veredicto {
        ABRE,
        CIERRA
    }

    AlertType tipo();

    /**
     * El veredicto de esta posición para esa regla, que ya le aplica al vehículo y está en horario;
     * vacío si no cambia nada o no hay dato para decidir.
     */
    Mono<Veredicto> evaluar(ReglaDeAlerta regla, PosicionEvaluada posicion);

    /**
     * Para el barrido, sin posición nueva: si la alerta abierta de una regla que sigue aplicando
     * debe seguir abierta.
     */
    Mono<Boolean> sigueCumpliendose(ReglaDeAlerta regla, Alert alerta, Instant ahora);
}
