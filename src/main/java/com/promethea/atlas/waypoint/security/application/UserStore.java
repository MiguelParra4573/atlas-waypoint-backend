package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UserStore {

    Mono<AppUser> guardar(AppUser usuario);

    Mono<AppUser> buscarPorId(UUID id);

    Mono<AppUser> buscarPorEmail(String email);

    Mono<Boolean> existeEmail(String email);

    Flux<AppUser> listar(UserFilter filtro, PageParams pagina);

    Mono<Long> contar(UserFilter filtro);

    /** Cuántos usuarios activos tienen un rol con ese permiso. */
    Mono<Long> contarActivosCon(Permission permiso);
}
