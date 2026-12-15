package com.promethea.atlas.waypoint.security.domain;

import java.util.Set;
import java.util.regex.Pattern;

public record Role(String code, String description, Set<Permission> permissions) {

    private static final Pattern FORMATO = Pattern.compile("^[A-Z][A-Z0-9_]*$");

    public Role {
        if (!FORMATO.matcher(code).matches()) {
            throw new InvalidRoleDefinitionException(
                    "code",
                    "El código del rol debe empezar con mayúscula y contener solo mayúsculas,"
                            + " dígitos o guiones bajos");
        }
        if (permissions.isEmpty()) {
            throw new InvalidRoleDefinitionException(
                    "permissions", "Un rol debe tener al menos un permiso");
        }
        permissions = Set.copyOf(permissions);
    }

    public Role conCambios(String description, Set<Permission> permissions) {
        return new Role(code, description, permissions);
    }

    public boolean puede(Permission permission) {
        return permissions.contains(permission);
    }

    public boolean permiteGestionarUsuarios() {
        return permissions.contains(Permission.GESTIONAR_USUARIOS);
    }
}
