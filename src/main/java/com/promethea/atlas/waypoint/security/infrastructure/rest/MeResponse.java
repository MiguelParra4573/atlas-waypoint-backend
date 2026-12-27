package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.application.Profile;
import java.util.Objects;
import java.util.UUID;

public record MeResponse(
        UUID id,
        String email,
        String fullName,
        String role,
        String roleName,
        String roleDescription) {

    public static MeResponse desde(Profile perfil) {
        return new MeResponse(
                Objects.requireNonNull(perfil.user().id()),
                perfil.user().email(),
                perfil.user().fullName(),
                perfil.role().code(),
                perfil.role().name(),
                perfil.role().description());
    }
}
