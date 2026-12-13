package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.security.domain.Role;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface RoleCatalogStore {

    Flux<PermissionDescription> permisos();

    Flux<Role> listar(PageParams pagina);

    Mono<Role> buscarPorCodigo(String code);

    Mono<Role> insertar(Role rol);

    Mono<Role> actualizar(Role rol);

    Mono<Boolean> tieneUsuarios(String code);

    Mono<Void> borrar(String code);

    Mono<Long> contar();
}
