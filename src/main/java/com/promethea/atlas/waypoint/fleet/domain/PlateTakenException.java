package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Al cambiar la placa de un vehículo, otra flota ya la tiene: choque (409), no dato inválido. */
public class PlateTakenException extends ConflictException {

    public PlateTakenException(String plate) {
        super("La placa " + plate + " ya pertenece a otro vehículo registrado");
    }
}
