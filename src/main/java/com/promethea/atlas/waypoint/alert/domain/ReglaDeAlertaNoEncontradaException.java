package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;

/** El tipo de alerta de la ruta no existe. */
public class ReglaDeAlertaNoEncontradaException extends NotFoundException {

    public ReglaDeAlertaNoEncontradaException(String tipo) {
        super("Este tipo de alerta no existe.", tipo);
    }
}
