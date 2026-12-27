package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.security.domain.DuplicateRoleCodeException;
import com.promethea.atlas.waypoint.security.domain.LastUserManagerException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.Role;
import com.promethea.atlas.waypoint.security.domain.RoleInUseException;
import com.promethea.atlas.waypoint.security.domain.RoleNotFoundException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class RoleService {

    private final RoleCatalogStore roles;
    private final UserStore usuarios;

    private final Clock clock;

    public RoleService(RoleCatalogStore roles, UserStore usuarios, Clock clock) {
        this.roles = roles;
        this.usuarios = usuarios;
        this.clock = clock;
    }

    public Flux<PermissionDescription> permisos() {
        return roles.permisos();
    }

    public Mono<PagedResult<Role>> listar(PageParams pagina) {
        return Mono.zip(
                roles.listar(pagina).collectList(),
                roles.contar(),
                (lista, total) -> new PagedResult<>(lista, pagina.page(), pagina.size(), total));
    }

    private static Set<Permission> aPermisos(List<String> codigos) {
        return codigos.stream().map(Permission::desde).collect(Collectors.toSet());
    }

    @Transactional
    public Mono<Role> crear(String code, String name, String description, List<String> permisos) {
        return Mono.fromCallable(() -> new Role(code, name, description, aPermisos(permisos)))
                .flatMap(
                        rol ->
                                roles.buscarPorCodigo(code)
                                        .hasElement()
                                        .flatMap(
                                                existe ->
                                                        existe
                                                                ? Mono.error(
                                                                        () ->
                                                                                new DuplicateRoleCodeException(
                                                                                        code))
                                                                : roles.insertar(rol)));
    }

    @Transactional
    public Mono<Role> editar(String code, String name, String description, List<String> permisos) {
        return usuarios.bloquearGestionDeUsuarios()
                .then(Mono.defer(() -> roles.buscarPorCodigo(code)))
                .switchIfEmpty(Mono.error(() -> new RoleNotFoundException(code)))
                .flatMap(
                        actual -> {
                            Role nuevo = actual.conCambios(name, description, aPermisos(permisos));
                            boolean pierdeGestor =
                                    actual.permiteGestionarUsuarios()
                                            && !nuevo.permiteGestionarUsuarios();
                            Mono<Role> guardado = roles.actualizar(nuevo);
                            return pierdeGestor ? guardado.flatMap(this::exigirGestor) : guardado;
                        });
    }

    private Mono<Role> exigirGestor(Role guardado) {
        return usuarios.contarActivosCon(Permission.GESTIONAR_USUARIOS, OffsetDateTime.now(clock))
                .flatMap(
                        cuenta ->
                                cuenta == 0
                                        ? Mono.error(() -> new LastUserManagerException())
                                        : Mono.just(guardado));
    }

    @Transactional
    public Mono<Void> borrar(String code) {
        return roles.buscarPorCodigo(code)
                .switchIfEmpty(Mono.error(() -> new RoleNotFoundException(code)))
                .flatMap(
                        rol ->
                                roles.tieneUsuarios(code)
                                        .flatMap(
                                                tiene ->
                                                        tiene
                                                                ? Mono.error(
                                                                        () ->
                                                                                new RoleInUseException(
                                                                                        code))
                                                                : roles.borrar(code)));
    }
}
