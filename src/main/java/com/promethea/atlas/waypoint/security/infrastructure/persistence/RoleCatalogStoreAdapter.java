package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.security.application.PermissionDescription;
import com.promethea.atlas.waypoint.security.application.RoleCatalogStore;
import com.promethea.atlas.waypoint.security.domain.DuplicateRoleCodeException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.Role;
import com.promethea.atlas.waypoint.security.domain.RoleInUseException;
import io.r2dbc.spi.Readable;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class RoleCatalogStoreAdapter implements RoleCatalogStore {

    private final DatabaseClient client;
    private final ReactiveAuditorAware<UUID> auditor;

    public RoleCatalogStoreAdapter(DatabaseClient client, ReactiveAuditorAware<UUID> auditor) {
        this.client = client;
        this.auditor = auditor;
    }

    private static Role aRol(Readable fila) {
        return new Role(
                texto(fila, "code"),
                texto(fila, "name"),
                texto(fila, "description"),
                Set.of(Objects.requireNonNull(fila.get("permisos", String[].class))).stream()
                        .map(Permission::desde)
                        .collect(Collectors.toSet()));
    }

    private static String texto(Readable fila, String columna) {
        return Objects.requireNonNull(fila.get(columna, String.class));
    }

    @Override
    public Flux<PermissionDescription> permisos() {
        String sql = "SELECT code, description FROM permission ORDER BY code";
        return client.sql(sql)
                .map(
                        fila ->
                                new PermissionDescription(
                                        Objects.requireNonNull(fila.get("code", String.class))
                                                .transform(Permission::desde),
                                        Objects.requireNonNull(
                                                fila.get("description", String.class))))
                .all();
    }

    @Override
    public Mono<Role> buscarPorCodigo(String code) {
        String sql =
                "SELECT r.code, r.name, r.description, array_agg(rp.permission_code) AS permisos"
                    + " FROM role r JOIN role_permission rp on rp.role_code = r.code WHERE r.code ="
                    + " :code GROUP BY r.code";
        return client.sql(sql).bind("code", code).map(RoleCatalogStoreAdapter::aRol).one();
    }

    @Override
    public Flux<Role> listar(PageParams pagina) {
        String sql =
                "SELECT r.code, r.name, r.description, array_agg(rp.permission_code) AS permisos"
                        + " FROM role r JOIN role_permission rp on rp.role_code = r.code GROUP BY"
                        + " r.code ORDER BY r.code LIMIT :size OFFSET :offset";
        return client.sql(sql)
                .bind("size", pagina.size())
                .bind("offset", pagina.desplazamiento())
                .map(RoleCatalogStoreAdapter::aRol)
                .all();
    }

    @Override
    public Mono<Long> contar() {
        String sql = "SELECT count(*) AS total FROM role";
        return client.sql(sql)
                .map(fila -> Objects.requireNonNull(fila.get("total", Long.class)))
                .one();
    }

    private Mono<Void> conAutor(String sql, Role rol) {
        return auditor.getCurrentAuditor()
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(
                        autor -> {
                            var consulta =
                                    client.sql(sql)
                                            .bind("code", rol.code())
                                            .bind("name", rol.name())
                                            .bind("description", rol.description());
                            if (autor.isPresent()) {
                                consulta = consulta.bind("autor", autor.get());
                            } else {
                                consulta = consulta.bindNull("autor", UUID.class);
                            }
                            return consulta.then();
                        });
    }

    private Mono<Role> insertarPermisos(Role rol) {
        String sql =
                "INSERT INTO role_permission (role_code, permission_code) VALUES (:code, :permiso)";
        return Flux.fromIterable(rol.permissions())
                .concatMap(
                        permiso ->
                                client.sql(sql)
                                        .bind("code", rol.code())
                                        .bind("permiso", permiso.name())
                                        .then())
                .then(Mono.just(rol));
    }

    private Mono<Void> borrarPermisos(String code) {
        String sql = "DELETE FROM role_permission WHERE role_code = :code";
        return client.sql(sql).bind("code", code).then();
    }

    @Override
    public Mono<Role> insertar(Role rol) {
        String sql =
                "INSERT INTO role (code, name, description, created_by) VALUES (:code, :name,"
                        + " :description, :autor)";
        return conAutor(sql, rol)
                .then(Mono.defer(() -> insertarPermisos(rol)))
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicateRoleCodeException(rol.code()));
    }

    @Override
    public Mono<Role> actualizar(Role rol) {
        String sql =
                "UPDATE role SET name = :name, description = :description, updated_at = now(),"
                        + " updated_by = :autor WHERE code = :code";
        return conAutor(sql, rol)
                .then(borrarPermisos(rol.code()))
                .then(Mono.defer(() -> insertarPermisos(rol)));
    }

    @Override
    public Mono<Boolean> tieneUsuarios(String code) {
        String sql = "SELECT count(*) FROM app_user WHERE role = :code";
        return client.sql(sql)
                .bind("code", code)
                .map(fila -> Objects.requireNonNull(fila.get("count", Long.class)) > 0)
                .one();
    }

    @Override
    public Mono<Void> borrar(String code) {
        return borrarPermisos(code)
                .then(client.sql("DELETE FROM role WHERE code = :code").bind("code", code).then())
                .onErrorMap(
                        DataIntegrityViolationException.class, e -> new RoleInUseException(code));
    }
}
