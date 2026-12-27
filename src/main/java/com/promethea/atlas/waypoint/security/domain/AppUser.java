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
        @Nullable String phone,
        @Nullable String jobTitle,
        @Nullable String document,
        @Nullable OffsetDateTime lastLoginAt,
        @Nullable OffsetDateTime temporaryPasswordExpiresAt,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        @LastModifiedDate @Nullable OffsetDateTime updatedAt) {
    public AppUser {
        email = email.toLowerCase(Locale.ROOT);
        if (fullName.isBlank()) {
            throw new IllegalArgumentException("fullName no puede estar en blanco");
        }
    }

    public static AppUser nuevo(String email, String fullName, String passwordHash, String role) {
        return new AppUser(
                null,
                email,
                fullName,
                passwordHash,
                role,
                true,
                false,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    /** Alta hecha por un gestor con contraseña temporal: debe cambiarla al primer acceso. */
    public static AppUser nuevoConTemporal(
            String email, String fullName, String passwordHash, String role) {
        return alta(email, fullName, null, null, null, passwordHash, role);
    }

    /** Como {@link #nuevoConTemporal}, con los datos opcionales. */
    public static AppUser alta(
            String email,
            String fullName,
            @Nullable String phone,
            @Nullable String jobTitle,
            @Nullable String document,
            String passwordHash,
            String role) {
        return new AppUser(
                null,
                email,
                fullName,
                passwordHash,
                role,
                true,
                true,
                phone,
                jobTitle,
                document,
                null,
                null,
                null,
                null);
    }

    /** Sin el hash ni los datos personales, para que no terminen en un log. */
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
