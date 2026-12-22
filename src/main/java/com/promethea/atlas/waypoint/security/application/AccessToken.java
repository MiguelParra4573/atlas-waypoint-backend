package com.promethea.atlas.waypoint.security.application;

import java.time.OffsetDateTime;

/** Token de acceso; {@code mustChangePassword} indica que solo sirve para cambiar la clave. */
public record AccessToken(String value, OffsetDateTime expiresAt, boolean mustChangePassword) {

    @Override
    public String toString() {
        return "AccessToken[value=***, expiresAt=%s, mustChangePassword=%s]"
                .formatted(expiresAt, mustChangePassword);
    }
}
