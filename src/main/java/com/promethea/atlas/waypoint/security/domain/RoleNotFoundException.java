package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;

public class RoleNotFoundException extends NotFoundException {

    public RoleNotFoundException(String code) {
        super("No existe un rol con el código '" + code + "'");
    }
}
