package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class DuplicateRoleCodeException extends ConflictException {

    public DuplicateRoleCodeException(String code) {
        super("Ya existe un rol con el código '" + code + "'");
    }
}
