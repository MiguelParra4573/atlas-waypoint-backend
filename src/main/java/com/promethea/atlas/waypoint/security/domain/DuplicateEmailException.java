package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class DuplicateEmailException extends ConflictException {
    public DuplicateEmailException(String email) {
        super("Ya existe un usuario con el correo " + email);
    }
}
