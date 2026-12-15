package com.promethea.atlas.waypoint.security.application;

import java.time.OffsetDateTime;

public record AccessToken(String value, OffsetDateTime expiresAt) {

    @Override
    public String toString() {
        return "AccessToken[value=***, expiresAt=%s]".formatted(expiresAt);
    }
}
