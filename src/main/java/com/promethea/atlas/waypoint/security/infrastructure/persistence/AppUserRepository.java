package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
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

    /** Candado de aplicación: se suelta solo al terminar la transacción. */
    @Query("SELECT 1 FROM pg_advisory_xact_lock(hashtext('waypoint.gestion-de-usuarios'))")
    Mono<Integer> bloquearGestionDeUsuarios();

    /** Bloquea la fila sin impedir que otras tablas la referencien. */
    @Query("SELECT * FROM app_user WHERE id = :id FOR NO KEY UPDATE")
    Mono<AppUser> findByIdBloqueando(UUID id);

    @Modifying
    @Query(
            """
            UPDATE app_user
            SET email = :email,
                full_name = :fullName,
                phone = :phone,
                job_title = :jobTitle,
                document = :document,
                role = :rol,
                updated_at = now()
            WHERE id = :id
            """)
    Mono<Integer> actualizarDatos(
            UUID id,
            String email,
            String fullName,
            @Nullable String phone,
            @Nullable String jobTitle,
            @Nullable String document,
            String rol);

    @Modifying
    @Query("UPDATE app_user SET role = :rol, updated_at = now() WHERE id = :id")
    Mono<Integer> actualizarRol(UUID id, String rol);

    @Modifying
    @Query("UPDATE app_user SET active = :activo, updated_at = now() WHERE id = :id")
    Mono<Integer> actualizarEstado(UUID id, boolean activo);

    @Modifying
    @Query(
            """
            UPDATE app_user
            SET password_hash = :passwordHash,
                must_change_password = :debeCambiarla,
                temporary_password_expires_at = :temporalVence,
                updated_at = now()
            WHERE id = :id
            """)
    Mono<Integer> actualizarContrasena(
            UUID id,
            String passwordHash,
            boolean debeCambiarla,
            @Nullable OffsetDateTime temporalVence);

    @Modifying
    @Query("UPDATE app_user SET last_login_at = :cuando WHERE id = :id")
    Mono<Integer> registrarAcceso(UUID id, OffsetDateTime cuando);

    /** Activos e inactivos, ordenados por correo: es el listado de gestión. */
    @Query(
            """
            SELECT * FROM app_user
            WHERE (CAST(:rol AS text) IS NULL OR role = CAST(:rol AS text))
              AND (CAST(:activo AS boolean) IS NULL OR active = CAST(:activo AS boolean))
              AND (CAST(:patron AS text) IS NULL
                   OR email ILIKE CAST(:patron AS text) OR full_name ILIKE CAST(:patron AS text))
            ORDER BY email LIMIT :size OFFSET :offset
            """)
    Flux<AppUser> findPagina(
            @Nullable String rol,
            @Nullable Boolean activo,
            @Nullable String patron,
            int size,
            long offset);

    @Query(
            """
            SELECT count(*) FROM app_user
            WHERE (CAST(:rol AS text) IS NULL OR role = CAST(:rol AS text))
              AND (CAST(:activo AS boolean) IS NULL OR active = CAST(:activo AS boolean))
              AND (CAST(:patron AS text) IS NULL
                   OR email ILIKE CAST(:patron AS text) OR full_name ILIKE CAST(:patron AS text))
            """)
    Mono<Long> contarFiltrados(
            @Nullable String rol, @Nullable Boolean activo, @Nullable String patron);

    /**
     * Usuarios activos cuyo rol tiene ese permiso según la matriz de {@code role_permission}. Quien
     * tiene la contraseña temporal vencida no cuenta: no puede entrar.
     */
    @Query(
            """
            SELECT count(*) FROM app_user u
            JOIN role_permission rp ON rp.role_code = u.role
            WHERE u.active AND rp.permission_code = :permiso
              AND (NOT u.must_change_password
                   OR u.temporary_password_expires_at IS NULL
                   OR u.temporary_password_expires_at > :ahora)
            """)
    Mono<Long> contarActivosConPermiso(String permiso, OffsetDateTime ahora);
}
