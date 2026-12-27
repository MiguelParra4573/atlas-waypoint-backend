package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Role;

/** El usuario con el rol que tiene hoy en la base. */
public record Profile(AppUser user, Role role) {}
