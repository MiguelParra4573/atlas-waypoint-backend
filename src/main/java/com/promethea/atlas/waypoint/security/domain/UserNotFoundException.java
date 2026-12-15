package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class UserNotFoundException extends NotFoundException {
    public UserNotFoundException(UUID id) {
        super("No existe un usuario con el id " + id);
    }
}
