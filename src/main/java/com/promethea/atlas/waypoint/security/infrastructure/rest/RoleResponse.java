package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.domain.Role;
import java.util.List;

public record RoleResponse(String code, String description, List<String> permissions) {

    public static RoleResponse desde(Role rol) {
        return new RoleResponse(
                rol.code(),
                rol.description(),
                rol.permissions().stream().map(Enum::name).sorted().toList());
    }
}
