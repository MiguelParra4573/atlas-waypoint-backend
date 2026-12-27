package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;

/** No es una sesión abierta de ese usuario. Sale como 404. */
public class SessionNotFoundException extends NotFoundException {
    public SessionNotFoundException() {
        super("Esa sesión ya no está abierta.");
    }
}
