package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class DuplicateImeiException extends ConflictException {

    public DuplicateImeiException(String imei) {
        super("Ya existe un dispositivo con el IMEI " + imei);
    }
}
