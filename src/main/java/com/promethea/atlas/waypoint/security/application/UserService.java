package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.security.domain.ActiveUserReactivationException;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.DuplicateEmailException;
import com.promethea.atlas.waypoint.security.domain.InactiveUserPasswordResetException;
import com.promethea.atlas.waypoint.security.domain.InvalidRoleException;
import com.promethea.atlas.waypoint.security.domain.LastUserManagerException;
import com.promethea.atlas.waypoint.security.domain.OwnPasswordResetException;
import com.promethea.atlas.waypoint.security.domain.OwnRoleChangeException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.UserNotFoundException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Service
public class UserService {
    private final UserStore usuarios;
    private final RoleStore roles;
    private final PasswordHasher hasher;
    private final TemporaryPasswordGenerator generador;
    private final RefreshTokenStore refreshTokens;
    private final SecurityProperties propiedades;
    private final Clock clock;
    private final TransactionalOperator transaccion;
    private final RecuperacionDeAcceso recuperacion;

    public UserService(
            UserStore usuarios,
            RoleStore roles,
            PasswordHasher hasher,
            TemporaryPasswordGenerator generador,
            RefreshTokenStore refreshTokens,
            SecurityProperties propiedades,
            Clock clock,
            TransactionalOperator transaccion,
            RecuperacionDeAcceso recuperacion) {
        this.usuarios = usuarios;
        this.roles = roles;
        this.hasher = hasher;
        this.generador = generador;
        this.refreshTokens = refreshTokens;
        this.propiedades = propiedades;
        this.clock = clock;
        this.transaccion = transaccion;
        this.recuperacion = recuperacion;
    }

    public Mono<UserWithTemporaryPassword> crear(DatosDeUsuario datos, String role) {
        return validarRol(role)
                .flatMap(
                        rol ->
                                usuarios.existeEmail(datos.email())
                                        .flatMap(
                                                existe ->
                                                        existe
                                                                ? Mono.error(
                                                                        () ->
                                                                                new DuplicateEmailException(
                                                                                        datos
                                                                                                .email()))
                                                                : darDeAlta(datos, rol)));
    }

    /** Con la invitación enviada no se entrega la temporal: el usuario crea su contraseña. */
    private Mono<UserWithTemporaryPassword> darDeAlta(DatosDeUsuario datos, String rol) {
        String temporal = generador.generar();
        return hasher.hash(temporal)
                .flatMap(
                        hash ->
                                usuarios.insertar(
                                        AppUser.alta(
                                                datos.email(),
                                                datos.fullName(),
                                                datos.phone(),
                                                datos.jobTitle(),
                                                datos.document(),
                                                hash,
                                                rol,
                                                vencimientoTemporal())))
                .flatMap(
                        guardado ->
                                recuperacion
                                        .invitar(guardado)
                                        .map(
                                                invitado ->
                                                        new UserWithTemporaryPassword(
                                                                guardado,
                                                                invitado ? null : temporal)));
    }

    public Mono<AppUser> obtener(UUID id) {
        return releer(id);
    }

    /**
     * Reemplaza los datos y el rol en una sola operación.
     *
     * @param actor quien lo pide, sacado de su token: no puede cambiar su propio rol
     */
    @Transactional
    public Mono<EdicionDeUsuario> editar(UUID id, UUID actor, DatosDeUsuario datos, String role) {
        return validarRol(role)
                .flatMap(
                        rol ->
                                conCambioDeRol(id, actor, rol)
                                        .flatMap(
                                                previo ->
                                                        usuarios.actualizarDatos(id, datos, rol)
                                                                .then(releer(id))
                                                                .map(
                                                                        guardado ->
                                                                                new EdicionDeUsuario(
                                                                                        guardado,
                                                                                        !previo.role()
                                                                                                .equals(
                                                                                                        rol)))));
    }

    @Transactional
    public Mono<AppUser> cambiarRol(UUID id, UUID actor, String role) {
        return validarRol(role)
                .flatMap(
                        rol ->
                                conCambioDeRol(id, actor, rol)
                                        .flatMap(
                                                usuario ->
                                                        usuario.role().equals(rol)
                                                                ? Mono.just(usuario)
                                                                : usuarios.actualizarRol(id, rol)
                                                                        .then(releer(id))));
    }

    /**
     * El usuario bloqueado y con las reglas de cambio de rol ya comprobadas: no es el propio y no
     * deja al sistema sin gestores.
     */
    private Mono<AppUser> conCambioDeRol(UUID id, UUID actor, String rol) {
        return usuarios.bloquearGestionDeUsuarios()
                .then(bloquear(id))
                .flatMap(
                        usuario -> {
                            if (usuario.role().equals(rol)) {
                                return Mono.just(usuario);
                            }
                            if (id.equals(actor)) {
                                return Mono.error(OwnRoleChangeException::new);
                            }
                            return exigirQueQuedeUnGestor(usuario, rol, usuario.active())
                                    .thenReturn(usuario);
                        });
    }

    @Transactional
    public Mono<AppUser> desactivar(UUID id) {
        return usuarios.bloquearGestionDeUsuarios()
                .then(bloquear(id))
                .flatMap(
                        usuario -> {
                            if (!usuario.active()) {
                                return Mono.just(usuario);
                            }
                            return exigirQueQuedeUnGestor(usuario, usuario.role(), false)
                                    .then(Mono.defer(() -> usuarios.actualizarEstado(id, false)))
                                    .then(releer(id));
                        })
                .flatMap(usuario -> refreshTokens.revocarDelUsuario(id).thenReturn(usuario));
    }

    /**
     * Sin contraseña nueva es idempotente. Con ella solo vale para un inactivo: la de un activo se
     * restablece, que además cierra sus sesiones.
     */
    public Mono<UserWithTemporaryPassword> reactivar(UUID id, boolean contrasenaNueva) {
        if (!contrasenaNueva) {
            return transaccion.transactional(activar(id));
        }
        return nuevaTemporal()
                .flatMap(temporal -> transaccion.transactional(activarCon(id, temporal)));
    }

    private Mono<UserWithTemporaryPassword> activar(UUID id) {
        return bloquear(id)
                .flatMap(
                        usuario ->
                                usuario.active()
                                        ? Mono.just(usuario)
                                        : usuarios.actualizarEstado(id, true).then(releer(id)))
                .map(usuario -> new UserWithTemporaryPassword(usuario, null));
    }

    private Mono<UserWithTemporaryPassword> activarCon(UUID id, Temporal temporal) {
        return bloquear(id)
                .flatMap(
                        usuario ->
                                usuario.active()
                                        ? Mono.error(ActiveUserReactivationException::new)
                                        : usuarios.actualizarEstado(id, true)
                                                .then(ponerTemporal(id, temporal)));
    }

    /**
     * Contraseña temporal nueva y sesiones cerradas, las dos cosas o ninguna.
     *
     * @param actor quien lo pide, sacado de su token: la propia no se restablece
     */
    public Mono<UserWithTemporaryPassword> restablecerContrasena(UUID id, UUID actor) {
        if (id.equals(actor)) {
            return Mono.error(new OwnPasswordResetException());
        }
        return nuevaTemporal()
                .flatMap(temporal -> transaccion.transactional(restablecer(id, temporal)));
    }

    private Mono<UserWithTemporaryPassword> restablecer(UUID id, Temporal temporal) {
        return bloquear(id)
                .flatMap(
                        usuario ->
                                usuario.active()
                                        ? ponerTemporal(id, temporal)
                                        : Mono.error(InactiveUserPasswordResetException::new))
                .flatMap(resultado -> refreshTokens.revocarDelUsuario(id).thenReturn(resultado));
    }

    /** Se genera y se le calcula el hash antes de abrir la transacción: BCrypt tarda. */
    private Mono<Temporal> nuevaTemporal() {
        return Mono.defer(
                () -> {
                    String texto = generador.generar();
                    return hasher.hash(texto).map(hash -> new Temporal(texto, hash));
                });
    }

    private Mono<UserWithTemporaryPassword> ponerTemporal(UUID id, Temporal temporal) {
        return usuarios.actualizarContrasena(id, temporal.hash(), true, vencimientoTemporal())
                .then(releer(id))
                .map(guardado -> new UserWithTemporaryPassword(guardado, temporal.texto()));
    }

    private OffsetDateTime vencimientoTemporal() {
        return OffsetDateTime.now(clock).plus(propiedades.temporaryPasswordTtl());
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

    private Mono<AppUser> bloquear(UUID id) {
        return Mono.defer(() -> usuarios.buscarPorIdBloqueando(id))
                .switchIfEmpty(Mono.error(() -> new UserNotFoundException(id)));
    }

    /** El usuario tal como quedó tras actualizarlo. */
    private Mono<AppUser> releer(UUID id) {
        return Mono.defer(() -> usuarios.buscarPorId(id))
                .switchIfEmpty(Mono.error(() -> new UserNotFoundException(id)));
    }

    /**
     * Falla si el cambio deja el sistema sin ningún usuario activo que gestione usuarios
     * (G-WPT-047). Solo cuenta gestores cuando el cambio le quita ese permiso a un usuario activo
     * que lo tenía.
     */
    private Mono<Void> exigirQueQuedeUnGestor(
            AppUser actual, String rolNuevo, boolean activoNuevo) {
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        // Quien tiene la temporal vencida no puede entrar: no cuenta, así que perderlo no resta.
        boolean puedeEntrar = actual.active() && !actual.temporalVencida(ahora);
        return Mono.zip(
                        gestionaUsuarios(actual.role(), puedeEntrar),
                        gestionaUsuarios(rolNuevo, activoNuevo))
                .filter(antesYDespues -> antesYDespues.getT1() && !antesYDespues.getT2())
                .flatMap(pierde -> usuarios.contarActivosCon(Permission.GESTIONAR_USUARIOS, ahora))
                .filter(gestores -> gestores <= 1)
                .flatMap(gestores -> Mono.error(new LastUserManagerException()))
                .then();
    }

    private Mono<Boolean> gestionaUsuarios(String rol, boolean activo) {
        if (!activo) {
            return Mono.just(false);
        }
        return roles.tienePermiso(rol, Permission.GESTIONAR_USUARIOS);
    }

    private record Temporal(String texto, String hash) {
        @Override
        public String toString() {
            return "Temporal[***]";
        }
    }
}
