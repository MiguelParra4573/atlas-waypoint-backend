package com.promethea.atlas.waypoint.security.application;

import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** Lo que un gestor escribe de una persona, ya validado y normalizado. */
public record DatosDeUsuario(
        String email,
        String fullName,
        @Nullable String phone,
        @Nullable String jobTitle,
        @Nullable String document) {

    public DatosDeUsuario {
        email = email.toLowerCase(Locale.ROOT);
    }

    /** Sin la cédula ni el teléfono, para que no terminen en un log. */
    @Override
    public String toString() {
        return "DatosDeUsuario[email=%s]".formatted(email);
    }
}
