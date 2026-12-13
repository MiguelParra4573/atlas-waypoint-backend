package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.Permission;

/** Un permiso con el texto que lo explica, que vive en la tabla {@code permission}. */
public record PermissionDescription(Permission permission, String description) {}
