package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;

/** El tipo de alerta de la ruta no existe, o no tiene una regla de fábrica que editar. */
public class ReglaDeAlertaNoEncontradaException extends NotFoundException {

    public ReglaDeAlertaNoEncontradaException(String tipo) {
        super("Este tipo de alerta no existe.", tipo);
    }

    /** El tipo existe pero solo como reglas propias. */
    public ReglaDeAlertaNoEncontradaException(AlertType tipo) {
        super("Este tipo de alerta solo se puede usar en una regla propia.", tipo);
    }
}
