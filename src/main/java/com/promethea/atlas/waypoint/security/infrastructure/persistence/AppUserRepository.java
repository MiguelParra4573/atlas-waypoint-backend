package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface AppUserRepository extends ReactiveCrudRepository<AppUser, UUID> {

    /** Recibe el correo en minúsculas, como lo guarda la base. */
    Mono<Boolean> existsByEmail(String email);

    /** La usará P07 para iniciar sesión. */
    Mono<AppUser> findByEmail(String email);

    /** Activos e inactivos, ordenados por correo: es el listado de gestión. */
    @Query("SELECT * FROM app_user ORDER BY email LIMIT :size OFFSET :offset")
    Flux<AppUser> findPagina(int size, long offset);

    /** Usuarios activos cuyo rol tiene ese permiso según la matriz de {@code role_permission}. */
    @Query(
            """
            SELECT count(*) FROM app_user u
            JOIN role_permission rp ON rp.role_code = u.role
            WHERE u.active AND rp.permission_code = :permiso
            """)
    Mono<Long> contarActivosConPermiso(String permiso);
}
