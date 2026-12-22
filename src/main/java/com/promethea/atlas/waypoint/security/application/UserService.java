package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.DuplicateEmailException;
import com.promethea.atlas.waypoint.security.domain.InvalidRoleException;
import com.promethea.atlas.waypoint.security.domain.LastUserManagerException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.UserNotFoundException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

@Service
public class UserService {
    private final UserStore usuarios;
    private final RoleStore roles;
    private final PasswordHasher hasher;
    private final TemporaryPasswordGenerator generador;
    private final RefreshTokenStore refreshTokens;

    public UserService(
            UserStore usuarios,
            RoleStore roles,
            PasswordHasher hasher,
            TemporaryPasswordGenerator generador,
            RefreshTokenStore refreshTokens) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.hasher = hasher;
        this.generador = generador;
        this.refreshTokens = refreshTokens;
    }

    public Mono<UserWithTemporaryPassword> crear(String email, String fullName, String role) {
        String correo = email.toLowerCase(Locale.ROOT);
        return validarRol(role)
                .flatMap(
                        rol ->
                                usuarios.existeEmail(correo)
                                        .flatMap(
                                                existe -> {
                                                    if (existe) {
                                                        return Mono.error(
                                                                () ->
                                                                        new DuplicateEmailException(
                                                                                correo));
                                                    }
                                                    String temporal = generador.generar();
                                                    return hasher.hash(temporal)
                                                            .flatMap(
                                                                    hash ->
                                                                            usuarios.guardar(
                                                                                    AppUser
                                                                                            .nuevoConTemporal(
                                                                                                    correo,
                                                                                                    fullName,
                                                                                                    hash,
                                                                                                    rol)))
                                                            .map(
                                                                    guardado ->
                                                                            new UserWithTemporaryPassword(
                                                                                    guardado,
                                                                                    temporal));
                                                }));
    }

    public Mono<AppUser> cambiarRol(UUID id, String role) {
        return validarRol(role)
                .flatMap(
                        rol ->
                                usuarios.buscarPorId(id)
                                        .switchIfEmpty(
                                                Mono.error(() -> new UserNotFoundException(id)))
                                        .flatMap(
                                                usuario -> {
                                                    if (usuario.role().equals(rol)) {
                                                        return Mono.just(usuario);
                                                    }
                                                    return guardarSinDejarSinGestor(
                                                            usuario, usuario.conRol(rol));
                                                }));
    }

    @Transactional
    public Mono<AppUser> desactivar(UUID id) {
        return usuarios.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new UserNotFoundException(id)))
                .flatMap(
                        usuario -> {
                            if (!usuario.active()) {
                                return Mono.just(usuario);
                            }
                            return guardarSinDejarSinGestor(usuario, usuario.desactivado());
                        })
                .flatMap(usuario -> refreshTokens.revocarDelUsuario(id).thenReturn(usuario));
    }

    public Mono<UserWithTemporaryPassword> reactivar(UUID id, boolean contrasenaNueva) {
        return usuarios.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new UserNotFoundException(id)))
                .flatMap(
                        usuario -> {
                            if (!contrasenaNueva) {
                                return usuarios.guardar(usuario.reactivado())
                                        .map(
                                                guardado ->
                                                        new UserWithTemporaryPassword(
                                                                guardado, null));
                            }
                            String temporal = generador.generar();
                            return hasher.hash(temporal)
                                    .flatMap(
                                            hash ->
                                                    usuarios.guardar(
                                                            usuario.reactivado()
                                                                    .conContrasena(hash)))
                                    .map(
                                            guardado ->
                                                    new UserWithTemporaryPassword(
                                                            guardado, temporal));
                        });
    }

    public Mono<PagedResult<AppUser>> listar(UserFilter filtro, PageParams pagina) {
        return Mono.zip(
                usuarios.listar(filtro, pagina).collectList(),
                usuarios.contar(filtro),
                (lista, total) -> new PagedResult<>(lista, pagina.page(), pagina.size(), total));
    }

    /** El mismo código si está en el catálogo de roles de la base; si no, error 422. */
    private Mono<String> validarRol(String rol) {
        return roles.existe(rol)
                .flatMap(
                        existe ->
                                existe
                                        ? Mono.just(rol)
                                        : Mono.error(() -> new InvalidRoleException(rol)));
    }

    /**
     * Guarda el cambio, salvo que deje el sistema sin ningún usuario activo que gestione usuarios
     * (G-WPT-047). Solo cuenta gestores cuando el cambio le quita ese permiso a un usuario activo
     * que lo tenía; los demás cambios se guardan directo.
     *
     * <p>Límite conocido: dos gestores que se desactivan el uno al otro a la vez ven los dos un
     * conteo de 2 y pasan. Cerrarlo exige un candado en la transacción; queda anotado en GAPS.
     */
    private Mono<AppUser> guardarSinDejarSinGestor(AppUser actual, AppUser cambiado) {
        return Mono.zip(gestionaUsuarios(actual), gestionaUsuarios(cambiado))
                .flatMap(
                        antesYDespues -> {
                            boolean pierdeElPermiso =
                                    antesYDespues.getT1() && !antesYDespues.getT2();
                            if (!pierdeElPermiso) {
                                return usuarios.guardar(cambiado);
                            }
                            return usuarios.contarActivosCon(Permission.GESTIONAR_USUARIOS)
                                    .flatMap(
                                            gestores ->
                                                    gestores <= 1
                                                            ? Mono.error(
                                                                    LastUserManagerException::new)
                                                            : usuarios.guardar(cambiado));
                        });
    }

    private Mono<Boolean> gestionaUsuarios(AppUser usuario) {
        if (!usuario.active()) {
            return Mono.just(false);
        }
        return roles.tienePermiso(usuario.role(), Permission.GESTIONAR_USUARIOS);
    }
}
