package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.Set;

public interface TokenIssuer {

    /** Claim que marca el token de quien debe cambiar su contraseña antes de usar la API. */
    String CLAIM_CAMBIO_DE_CLAVE = "pwdChange";

    AccessToken emitir(AppUser usuario, Set<Permission> permisos);
}
