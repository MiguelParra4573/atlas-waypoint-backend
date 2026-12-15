package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.Set;

public interface TokenIssuer {

    AccessToken emitir(AppUser usuario, Set<Permission> permisos);
}
