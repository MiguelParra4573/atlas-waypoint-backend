package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.InvalidCredentialsException;
import com.promethea.atlas.waypoint.security.domain.InvalidPasswordChangeException;
import com.promethea.atlas.waypoint.security.domain.InvalidSessionException;
import com.promethea.atlas.waypoint.security.domain.OrigenDeSesion;
import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import com.promethea.atlas.waypoint.security.domain.TemporaryPasswordExpiredException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Service
public class AuthService {

    private static final String HASH_DE_RELLENO =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserStore userStore;
    private final RoleStore roleStore;
    private final PasswordHasher passwordHasher;
    private final TokenIssuer tokenIssuer;
    private final RefreshTokenSecrets refreshTokenSecrets;
    private final RefreshTokenStore refreshTokenStore;
    private final SecurityProperties securityProperties;
    private final Clock clock;
    private final TransactionalOperator transaccion;

    public AuthService(
            UserStore userStore,
            RoleStore roleStore,
            PasswordHasher passwordHasher,
            TokenIssuer tokenIssuer,
            RefreshTokenSecrets refreshTokenSecrets,
            RefreshTokenStore refreshTokenStore,
            SecurityProperties securityProperties,
            Clock clock,
            TransactionalOperator transaccion) {
        this.userStore = userStore;
        this.roleStore = roleStore;
        this.passwordHasher = passwordHasher;
        this.tokenIssuer = tokenIssuer;
        this.refreshTokenSecrets = refreshTokenSecrets;
        this.refreshTokenStore = refreshTokenStore;
        this.securityProperties = securityProperties;
        this.clock = clock;
        this.transaccion = transaccion;
    }

    private OffsetDateTime vence() {
        return OffsetDateTime.now(clock).plus(securityProperties.refreshTtl());
    }

    private Mono<SessionTokens> abrir(AppUser usuario, String token, RefreshToken fila) {
        return roleStore
                .permisosDe(usuario.role())
                .flatMap(
                        permisos ->
                                refreshTokenStore
                                        .guardar(fila)
                                        .map(
                                                guardada -> {
                                                    AccessToken accessToken =
                                                            tokenIssuer.emitir(usuario, permisos);
                                                    return new SessionTokens(accessToken, token);
                                                }));
    }

    /**
     * La contraseña se comprueba fuera de toda transacción, para no retener una conexión mientras
     * BCrypt calcula. Solo si es correcta se abre la sesión, ya en una transacción.
     */
    public Mono<SessionTokens> iniciarSesion(
            String email, String contrasena, OrigenDeSesion origen) {
        return userStore
                .buscarPorEmail(email.toLowerCase(Locale.ROOT))
                .switchIfEmpty(
                        Mono.defer(
                                () ->
                                        passwordHasher
                                                .coincide(contrasena, HASH_DE_RELLENO)
                                                .then(Mono.empty())))
                .filterWhen(usuario -> passwordHasher.coincide(contrasena, usuario.passwordHash()))
                .switchIfEmpty(Mono.error(() -> new InvalidCredentialsException()))
                .flatMap(leido -> transaccion.transactional(abrirSesionNueva(leido, origen)));
    }

    /**
     * Relee el usuario con la fila bloqueada: un restablecimiento o una baja simultáneos no dejan
     * abierta una sesión con la contraseña anterior.
     */
    private Mono<SessionTokens> abrirSesionNueva(AppUser leido, OrigenDeSesion origen) {
        UUID userId = Objects.requireNonNull(leido.id());
        return userStore
                .buscarPorIdBloqueando(userId)
                .filter(actual -> actual.passwordHash().equals(leido.passwordHash()))
                .filter(AppUser::active)
                .switchIfEmpty(Mono.error(() -> new InvalidCredentialsException()))
                .flatMap(
                        usuario -> {
                            OffsetDateTime ahora = OffsetDateTime.now(clock);
                            if (usuario.temporalVencida(ahora)) {
                                return Mono.error(new TemporaryPasswordExpiredException());
                            }
                            String token = refreshTokenSecrets.generar();
                            RefreshToken fila =
                                    RefreshToken.deSesionNueva(
                                            userId,
                                            refreshTokenSecrets.huella(token),
                                            vence(),
                                            origen);
                            return abrir(usuario, token, fila)
                                    .flatMap(
                                            tokens ->
                                                    userStore
                                                            .registrarAcceso(userId, ahora)
                                                            .thenReturn(tokens));
                        });
    }

    private Mono<SessionTokens> rechazar(RefreshToken token) {
        return refreshTokenStore
                .revocarFamilia(token.familyId())
                .then(Mono.error(InvalidSessionException::new));
    }

    private Mono<SessionTokens> rotar(RefreshToken actual, AppUser usuario) {
        return refreshTokenStore
                .marcarUsado(Objects.requireNonNull(actual.id()))
                .filter(marcado -> marcado && usuario.active())
                .flatMap(
                        marcado -> {
                            String token = refreshTokenSecrets.generar();
                            RefreshToken fila =
                                    actual.siguiente(refreshTokenSecrets.huella(token), vence());
                            return abrir(usuario, token, fila);
                        })
                .switchIfEmpty(Mono.defer(() -> rechazar(actual)));
    }

    /**
     * Bloquea al usuario antes de tocar sus tokens: si a la vez se le cierra una sesión, o se
     * cierra primero y esta renovación ya no pasa, o esta termina y el cierre alcanza también al
     * token nuevo.
     */
    @Transactional(noRollbackFor = InvalidSessionException.class)
    public Mono<SessionTokens> refrescarSesion(String token) {
        return refreshTokenStore
                .buscarPorHuella(refreshTokenSecrets.huella(token))
                .switchIfEmpty(Mono.error(InvalidSessionException::new))
                .flatMap(
                        fila ->
                                userStore
                                        .buscarPorIdBloqueando(fila.userId())
                                        .switchIfEmpty(Mono.error(InvalidSessionException::new))
                                        .flatMap(
                                                usuario ->
                                                        renovable(fila, usuario)
                                                                ? rotar(fila, usuario)
                                                                : rechazar(fila)));
    }

    /** Una temporal vencida tampoco renueva la sesión que abrió cuando aún servía. */
    private boolean renovable(RefreshToken token, AppUser usuario) {
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        return token.vigente(ahora) && !usuario.temporalVencida(ahora);
    }

    @Transactional
    public Mono<Void> cerrarSesion(String token) {
        return refreshTokenStore
                .buscarPorHuella(refreshTokenSecrets.huella(token))
                .flatMap(
                        fila ->
                                userStore
                                        .buscarPorIdBloqueando(fila.userId())
                                        .then(
                                                Mono.defer(
                                                        () ->
                                                                refreshTokenStore.revocarFamilia(
                                                                        fila.familyId()))));
    }

    /**
     * Cambia la contraseña de quien la pide: valida la actual, exige una distinta, guarda el hash,
     * baja la marca de cambio obligatorio y revoca todos sus refresh tokens.
     *
     * <p>BCrypt se calcula fuera de la transacción, para no retener una conexión ni la fila
     * bloqueada mientras tanto. Al guardar se comprueba, ya con la fila bloqueada, que la
     * contraseña no cambió entretanto y que el usuario sigue activo.
     */
    public Mono<Void> cambiarContrasena(UUID userId, String actual, String nueva) {
        return userStore
                .buscarPorId(userId)
                .switchIfEmpty(Mono.error(InvalidSessionException::new))
                .flatMap(this::exigirQuePuedaCambiarla)
                .flatMap(
                        leido ->
                                hashDeLaNueva(leido, actual, nueva)
                                        .flatMap(
                                                hash ->
                                                        transaccion.transactional(
                                                                guardarContrasena(leido, hash))));
    }

    /** Sesión inválida si ya no está activo; 401 con su código si la temporal venció. */
    private Mono<AppUser> exigirQuePuedaCambiarla(AppUser usuario) {
        if (!usuario.active()) {
            return Mono.error(InvalidSessionException::new);
        }
        if (usuario.temporalVencida(OffsetDateTime.now(clock))) {
            return Mono.error(new TemporaryPasswordExpiredException());
        }
        return Mono.just(usuario);
    }

    private Mono<String> hashDeLaNueva(AppUser usuario, String actual, String nueva) {
        return passwordHasher
                .coincide(actual, usuario.passwordHash())
                .flatMap(
                        correcta ->
                                correcta
                                        ? passwordHasher.coincide(nueva, usuario.passwordHash())
                                        : Mono.<Boolean>error(
                                                InvalidPasswordChangeException::actualIncorrecta))
                .flatMap(
                        igual ->
                                igual
                                        ? Mono.<String>error(
                                                InvalidPasswordChangeException::igualALaActual)
                                        : passwordHasher.hash(nueva));
    }

    private Mono<Void> guardarContrasena(AppUser leido, String hash) {
        UUID userId = Objects.requireNonNull(leido.id());
        return userStore
                .buscarPorIdBloqueando(userId)
                .switchIfEmpty(Mono.error(InvalidSessionException::new))
                .flatMap(this::exigirQuePuedaCambiarla)
                .filter(usuario -> usuario.passwordHash().equals(leido.passwordHash()))
                .switchIfEmpty(Mono.error(InvalidPasswordChangeException::actualIncorrecta))
                .flatMap(
                        usuario ->
                                userStore
                                        .actualizarContrasena(userId, hash, false, null)
                                        .then(refreshTokenStore.revocarDelUsuario(userId)));
    }
}
