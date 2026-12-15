package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.Set;
import reactor.core.publisher.Mono;

/** Puerto de salida: el catálogo de roles y la matriz de permisos, que viven en la base. */
public interface RoleStore {

    /** Si el código es un rol del catálogo. La comparación es exacta: "admin" no es "ADMIN". */
    Mono<Boolean> existe(String rol);

    /** Si la matriz le da ese permiso al rol. Un rol que no existe no tiene ninguno. */
    Mono<Boolean> tienePermiso(String rol, Permission permiso);

    Mono<Set<Permission>> permisosDe(String rol);
}
