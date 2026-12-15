package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.security.application.RoleStore;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Implementa {@link RoleStore} con SQL directo sobre {@code role} y {@code role_permission}: son
 * tablas de catálogo sin entidad de dominio que mapear, así que no tienen repositorio de Spring
 * Data.
 */
@Component
public class RoleStoreAdapter implements RoleStore {

    private final DatabaseClient client;

    public RoleStoreAdapter(DatabaseClient client) {
        this.client = client;
    }

    @Override
    public Mono<Boolean> existe(String rol) {
        return client.sql("SELECT EXISTS (SELECT 1 FROM role WHERE code = :rol) AS existe")
                .bind("rol", rol)
                .map(fila -> Boolean.TRUE.equals(fila.get("existe", Boolean.class)))
                .one();
    }

    @Override
    public Mono<Boolean> tienePermiso(String rol, Permission permiso) {
        return client.sql(
                        """
                        SELECT EXISTS (
                            SELECT 1 FROM role_permission
                            WHERE role_code = :rol AND permission_code = :permiso
                        ) AS tiene
                        """)
                .bind("rol", rol)
                .bind("permiso", permiso.name())
                .map(fila -> Boolean.TRUE.equals(fila.get("tiene", Boolean.class)))
                .one();
    }

    @Override
    public Mono<Set<Permission>> permisosDe(String rol) {
        String sql = "SELECT permission_code FROM role_permission WHERE role_code = :rol";
        return client.sql(sql)
                .bind("rol", rol)
                .map(fila -> Permission.desde(fila.get("permission_code", String.class)))
                .all()
                .collect(Collectors.toSet());
    }
}
