package com.promethea.atlas.waypoint.security.application;

import org.jspecify.annotations.Nullable;

/**
 * Filtros opcionales del listado de usuarios; un componente nulo no filtra. {@code texto} busca por
 * correo o nombre sin distinguir mayúsculas.
 */
public record UserFilter(@Nullable String role, @Nullable Boolean active, @Nullable String texto) {

    public static UserFilter ninguno() {
        return new UserFilter(null, null, null);
    }

    /** Patrón LIKE (con % a los lados y los comodines del texto escapados), o nulo si no hay. */
    @Nullable public String patron() {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpio = texto.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + limpio + "%";
    }

    @Nullable public String rol() {
        return role == null || role.isBlank() ? null : role.trim();
    }
}
