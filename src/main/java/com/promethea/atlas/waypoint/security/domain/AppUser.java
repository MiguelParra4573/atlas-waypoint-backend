package com.promethea.atlas.waypoint.security.domain;

import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Table;

@Table("app_user")
public record AppUser(
        @Id @Nullable UUID id,
        String email,
        String fullName,
        String passwordHash,
        String role,
        boolean active,
        boolean mustChangePassword,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt) {
    public AppUser {
        email = email.toLowerCase(Locale.ROOT);
        if (fullName.isBlank()) {
            throw new IllegalArgumentException("fullName no puede estar en blanco");
        }
    }

    public static AppUser nuevo(String email, String fullName, String passwordHash, String role) {
        return new AppUser(null, email, fullName, passwordHash, role, true, false, null, null);
    }

    /** Alta hecha por un gestor con contraseña temporal: debe cambiarla al primer acceso. */
    public static AppUser nuevoConTemporal(
            String email, String fullName, String passwordHash, String role) {
        return new AppUser(null, email, fullName, passwordHash, role, true, true, null, null);
    }

    public AppUser conRol(String nuevo) {
        return new AppUser(
                id,
                email,
                fullName,
                passwordHash,
                nuevo,
                active,
                mustChangePassword,
                createdAt,
                updatedAt);
    }

    public AppUser desactivado() {
        return new AppUser(
                id,
                email,
                fullName,
                passwordHash,
                role,
                false,
                mustChangePassword,
                createdAt,
                updatedAt);
    }

    public AppUser reactivado() {
        return new AppUser(
                id,
                email,
                fullName,
                passwordHash,
                role,
                true,
                mustChangePassword,
                createdAt,
                updatedAt);
    }

    /** Contraseña temporal puesta por un gestor: obliga a cambiarla en el próximo acceso. */
    public AppUser conContrasena(String passwordHash) {
        return new AppUser(
                id, email, fullName, passwordHash, role, active, true, createdAt, updatedAt);
    }

    /** Contraseña elegida por el propio usuario: levanta la obligación de cambiarla. */
    public AppUser conContrasenaPropia(String passwordHash) {
        return new AppUser(
                id, email, fullName, passwordHash, role, active, false, createdAt, updatedAt);
    }

    @Override
    public String toString() {
        return "AppUser{"
                + "id="
                + id
                + ", email='"
                + email
                + '\''
                + ", role="
                + role
                + ", active="
                + active
                + '}';
    }
}
