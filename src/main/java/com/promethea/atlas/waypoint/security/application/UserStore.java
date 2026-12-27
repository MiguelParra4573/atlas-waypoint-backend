package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida de los usuarios. Sobre un usuario que ya existe no se reescribe la fila entera:
 * cada operación actualiza solo sus columnas, para que dos cambios simultáneos no se pisen.
 */
public interface UserStore {

    Mono<AppUser> insertar(AppUser usuario);

    Mono<AppUser> buscarPorId(UUID id);

    /**
     * Como {@link #buscarPorId}, pero deja la fila bloqueada hasta el fin de la transacción: todo
     * lo que cambia la contraseña, el estado o las sesiones de un usuario pasa antes por aquí.
     */
    Mono<AppUser> buscarPorIdBloqueando(UUID id);

    Mono<AppUser> buscarPorEmail(String email);

    Mono<Boolean> existeEmail(String email);

    Flux<AppUser> listar(UserFilter filtro, PageParams pagina);

    Mono<Long> contar(UserFilter filtro);

    /**
     * Hasta el fin de la transacción, nadie más puede quitarle a un usuario o a un rol el permiso
     * de gestionar usuarios. Se pide antes de leer lo que la regla del último gestor va a contar.
     */
    Mono<Void> bloquearGestionDeUsuarios();

    /** Cuántos usuarios activos, sin la temporal vencida, tienen un rol con ese permiso. */
    Mono<Long> contarActivosCon(Permission permiso, OffsetDateTime ahora);

    /** Correo, nombre, teléfono, cargo, cédula y rol. Lo que llega nulo queda sin valor. */
    Mono<Void> actualizarDatos(UUID id, DatosDeUsuario datos, String rol);

    Mono<Void> actualizarRol(UUID id, String rol);

    Mono<Void> actualizarEstado(UUID id, boolean activo);

    /** El vencimiento solo aplica a una temporal; nulo si no vence o si es la que eligió. */
    Mono<Void> actualizarContrasena(
            UUID id,
            String passwordHash,
            boolean debeCambiarla,
            @Nullable OffsetDateTime temporalVence);

    /** No cambia la fecha de actualización: entrar no edita al usuario. */
    Mono<Void> registrarAcceso(UUID id, OffsetDateTime cuando);
}
