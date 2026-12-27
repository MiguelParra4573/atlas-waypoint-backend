package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.application.UserWithTemporaryPassword;
import org.jspecify.annotations.Nullable;

public record CreatedUserResponse(UserResponse user, @Nullable String temporaryPassword) {
    public static CreatedUserResponse desde(UserWithTemporaryPassword resultado) {
        return new CreatedUserResponse(
                UserResponse.desde(resultado.user()), resultado.temporaryPassword());
    }

    /** Sin la contraseña temporal. */
    @Override
    public String toString() {
        return "CreatedUserResponse[user=%s]".formatted(user);
    }
}
