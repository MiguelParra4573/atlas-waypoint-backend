package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class RoleInUseException extends ConflictException {

    public RoleInUseException(String code) {
        super(
                "No se puede borrar el rol '"
                        + code
                        + "' porque algún usuario lo tiene. Cambia el rol de esos usuarios antes de"
                        + " borrarlo.");
    }
}
