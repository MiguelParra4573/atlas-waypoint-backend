package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class RoleInUseException extends ConflictException {

    public RoleInUseException(String code) {
        super(
                "El rol «"
                        + code
                        + "» no se puede borrar porque hay usuarios que lo tienen. Cambia su rol"
                        + " antes de borrarlo.");
    }
}
