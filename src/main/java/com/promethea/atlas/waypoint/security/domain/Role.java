package com.promethea.atlas.waypoint.security.domain;

import java.util.Set;
import java.util.regex.Pattern;

public record Role(String code, String name, String description, Set<Permission> permissions) {

    /** Lo que admite la columna {@code role.name}. */
    public static final int MAXIMO_DEL_NOMBRE = 60;

    private static final Pattern FORMATO = Pattern.compile("^[A-Z][A-Z0-9_]*$");

    public Role {
        if (!FORMATO.matcher(code).matches()) {
            throw new InvalidRoleDefinitionException(
                    "code",
                    "El código del rol debe empezar con mayúscula y contener solo mayúsculas,"
                            + " dígitos o guiones bajos");
        }
        name = name.strip();
        if (name.length() > MAXIMO_DEL_NOMBRE || name.codePoints().noneMatch(Character::isLetter)) {
            throw new InvalidRoleDefinitionException(
                    "name",
                    "El nombre del rol debe tener de 1 a 60 caracteres y al menos una letra");
        }
        if (permissions.isEmpty()) {
            throw new InvalidRoleDefinitionException(
                    "permissions", "Un rol debe tener al menos un permiso");
        }
        permissions = Set.copyOf(permissions);
    }

    public Role conCambios(String name, String description, Set<Permission> permissions) {
        return new Role(code, name, description, permissions);
    }

    public boolean puede(Permission permission) {
        return permissions.contains(permission);
    }

    public boolean permiteGestionarUsuarios() {
        return permissions.contains(Permission.GESTIONAR_USUARIOS);
    }
}
