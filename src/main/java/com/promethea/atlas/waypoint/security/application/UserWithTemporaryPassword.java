package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import org.jspecify.annotations.Nullable;

public record UserWithTemporaryPassword(AppUser user, @Nullable String temporaryPassword) {
    @Override
    public String toString() {
        return "UserWithTemporaryPassword{" + "user=" + user + '}';
    }
}
