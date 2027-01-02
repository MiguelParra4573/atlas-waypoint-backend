package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.auditoria.AccionAuditada;
import com.promethea.atlas.waypoint.common.auditoria.RegistroDeAuditoria;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.EnlaceDeAcceso;
import com.promethea.atlas.waypoint.security.domain.InvalidAccessLinkException;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** Cada usuario pone su contraseña con un enlace que recibe en su correo, sin administrador. */
@Service
public class RecuperacionDeAcceso {

    private static final Logger LOG = LoggerFactory.getLogger(RecuperacionDeAcceso.class);

    private final UserStore usuarios;
    private final EnlaceDeAccesoStore enlaces;
    private final RefreshTokenStore refreshTokens;
    private final RefreshTokenSecrets secretos;
    private final PasswordHasher hasher;
    private final CorreoDeAcceso correo;
    private final RegistroDeAuditoria auditoria;
    private final AccesoProperties propiedades;
    private final SecurityProperties seguridad;
    private final Clock clock;
    private final TransactionalOperator transaccion;

    public RecuperacionDeAcceso(
            UserStore usuarios,
            EnlaceDeAccesoStore enlaces,
            RefreshTokenStore refreshTokens,
            RefreshTokenSecrets secretos,
            PasswordHasher hasher,
            CorreoDeAcceso correo,
            RegistroDeAuditoria auditoria,
            AccesoProperties propiedades,
            SecurityProperties seguridad,
            Clock clock,
            TransactionalOperator transaccion) {
        this.usuarios = usuarios;
        this.enlaces = enlaces;
        this.refreshTokens = refreshTokens;
        this.secretos = secretos;
        this.hasher = hasher;
        this.correo = correo;
        this.auditoria = auditoria;
        this.propiedades = propiedades;
        this.seguridad = seguridad;
        this.clock = clock;
        this.transaccion = transaccion;
    }

    /**
     * Acepta la solicitud y la atiende en segundo plano: ni la respuesta ni lo que tarda revelan si
     * el correo tiene cuenta.
     */
    public Mono<Void> solicitar(String email) {
        if (!propiedades.correoActivo()) {
            return Mono.error(new RecoveryUnavailableException());
        }
        return Mono.fromRunnable(
                () ->
                        atender(email)
                                .subscribeOn(Schedulers.boundedElastic())
                                .subscribe(
                                        null,
                                        error ->
                                                LOG.error(
                                                        "No se pudo enviar el enlace de"
                                                                + " recuperación",
                                                        error)));
    }

    private Mono<Void> atender(String email) {
        OffsetDateTime limite = OffsetDateTime.now(clock).minus(propiedades.esperaEntreEnlaces());
        return usuarios.buscarPorEmail(email.toLowerCase(Locale.ROOT))
                .filter(AppUser::active)
                .flatMap(
                        usuario ->
                                emitir(usuario, propiedades.enlaceTtl(), limite)
                                        .flatMap(
                                                enlace ->
                                                        auditar(
                                                                        // Cualquiera puede escribir
                                                                        // un correo ajeno.
                                                                        null,
                                                                        usuario,
                                                                        "SOLICITAR_RECUPERACION",
                                                                        "/auth/password-reset",
                                                                        202)
                                                                .then(
                                                                        correo.restablecer(
                                                                                usuario,
                                                                                enlace,
                                                                                propiedades
                                                                                        .enlaceTtl()))));
    }

    /**
     * Envía a un usuario recién creado el enlace para crear su contraseña.
     *
     * @return si el correo salió; si no, quien lo crea tiene que entregarle la temporal
     */
    public Mono<Boolean> invitar(AppUser usuario) {
        if (!propiedades.correoActivo()) {
            return Mono.just(false);
        }
        Duration vigencia = seguridad.temporaryPasswordTtl();
        return emitir(usuario, vigencia, OffsetDateTime.now(clock))
                .flatMap(enlace -> correo.invitar(usuario, enlace, vigencia).thenReturn(true))
                .defaultIfEmpty(false)
                .onErrorResume(
                        error -> {
                            LOG.error("No se pudo enviar la invitación", error);
                            return Mono.just(false);
                        });
    }

    /** El enlace listo para el correo, o vacío si al usuario se le envió otro hace muy poco. */
    private Mono<String> emitir(AppUser usuario, Duration vigencia, OffsetDateTime limite) {
        String secreto = secretos.generar();
        OffsetDateTime ahora = OffsetDateTime.now(clock);
        EnlaceDeAcceso enlace =
                new EnlaceDeAcceso(
                        Objects.requireNonNull(usuario.id()),
                        secretos.huella(secreto),
                        credencial(usuario),
                        ahora.plus(vigencia),
                        ahora);
        // Tras la almohadilla, el navegador no envía el secreto a ningún servidor ni a sus logs.
        return enlaces.reemplazar(enlace, limite)
                .filter(guardado -> guardado)
                .map(guardado -> seguridad.frontendOrigin() + "/crear-contrasena#token=" + secreto);
    }

    /**
     * Guarda la contraseña elegida y cierra todas las sesiones. El enlace se revisa antes de
     * calcular BCrypt, para no gastar CPU con uno inválido, y otra vez con la fila bloqueada.
     */
    public Mono<Void> restablecer(String secreto, String nueva) {
        return enlaces.buscarPorHuella(secretos.huella(secreto))
                .filter(enlace -> enlace.vigente(OffsetDateTime.now(clock)))
                .filterWhen(
                        enlace ->
                                usuarios.buscarPorId(enlace.userId())
                                        .map(usuario -> sirve(enlace, usuario))
                                        .defaultIfEmpty(false))
                .switchIfEmpty(Mono.error(InvalidAccessLinkException::new))
                .flatMap(
                        enlace ->
                                hasher.hash(nueva)
                                        .flatMap(
                                                hash ->
                                                        transaccion.transactional(
                                                                guardar(enlace, hash))))
                .flatMap(this::avisarCambio);
    }

    private Mono<AppUser> guardar(EnlaceDeAcceso enlace, String hash) {
        UUID id = enlace.userId();
        return usuarios.buscarPorIdBloqueando(id)
                .filter(usuario -> sirve(enlace, usuario))
                .switchIfEmpty(Mono.error(InvalidAccessLinkException::new))
                .flatMap(
                        usuario ->
                                usuarios.actualizarContrasena(id, hash, false, null)
                                        .then(Mono.defer(() -> refreshTokens.revocarDelUsuario(id)))
                                        .then(
                                                Mono.defer(
                                                        () ->
                                                                auditar(
                                                                        id,
                                                                        usuario,
                                                                        "RECUPERAR_CONTRASENA",
                                                                        "/auth/password-reset/confirm",
                                                                        204)))
                                        .thenReturn(usuario));
    }

    private boolean sirve(EnlaceDeAcceso enlace, AppUser usuario) {
        return usuario.active() && enlace.credentialHash().equals(credencial(usuario));
    }

    private String credencial(AppUser usuario) {
        return secretos.huella(usuario.email() + '\n' + usuario.passwordHash());
    }

    /** La contraseña ya cambió: si el aviso no sale, se registra y se sigue. */
    private Mono<Void> avisarCambio(AppUser usuario) {
        if (!propiedades.correoActivo()) {
            return Mono.empty();
        }
        return correo.avisarCambio(usuario)
                .onErrorResume(
                        error -> {
                            LOG.error("No se pudo avisar del cambio de contraseña", error);
                            return Mono.empty();
                        });
    }

    private Mono<Void> auditar(
            @Nullable UUID autor, AppUser usuario, String accion, String ruta, int estado) {
        return auditoria.registrar(
                autor,
                new AccionAuditada(accion, "users", usuario.id(), null),
                "POST",
                ruta,
                estado);
    }
}
