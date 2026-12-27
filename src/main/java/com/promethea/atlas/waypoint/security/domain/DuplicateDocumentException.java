package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class DuplicateDocumentException extends ConflictException {
    public DuplicateDocumentException() {
        super("Ya existe un usuario con esa cédula.");
    }
}
