package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.application.AccessToken;
import java.time.OffsetDateTime;

public record AccessTokenResponse(
        String accessToken, OffsetDateTime expiresAt, boolean mustChangePassword) {

    public static AccessTokenResponse desde(AccessToken token) {
        return new AccessTokenResponse(
                token.value(), token.expiresAt(), token.mustChangePassword());
    }
}
