package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.application.PermissionDescription;

public record PermissionResponse(String code, String description) {

    public static PermissionResponse desde(PermissionDescription permiso) {
        return new PermissionResponse(permiso.permission().name(), permiso.description());
    }
}
