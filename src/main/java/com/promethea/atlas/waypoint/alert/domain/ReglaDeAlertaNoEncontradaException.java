package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;

/** El tipo de alerta de la ruta no existe, o no tiene una regla de fábrica que editar. */
public class ReglaDeAlertaNoEncontradaException extends NotFoundException {

    public ReglaDeAlertaNoEncontradaException(String tipo) {
        super("No existe el tipo de alerta '" + tipo + "'");
    }

    /** El tipo existe pero solo como reglas propias. */
    public ReglaDeAlertaNoEncontradaException(AlertType tipo) {
        super("El tipo " + tipo + " solo existe como regla propia");
    }
}
