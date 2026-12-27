package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.SessionNotFoundException;
import com.promethea.atlas.waypoint.security.domain.UserNotFoundException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Las sesiones abiertas de un usuario, vistas por quien los gestiona. Cerrar una invalida su
 * refresh token; el access token ya emitido sigue sirviendo hasta que vence.
 */
@Service
public class UserSessionService {

    private final UserStore usuarios;
    private final RefreshTokenStore refreshTokens;
    private final Clock clock;

    public UserSessionService(UserStore usuarios, RefreshTokenStore refreshTokens, Clock clock) {
        this.usuarios = usuarios;
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    public Flux<SesionVigente> listar(UUID userId) {
        return exigir(usuarios.buscarPorId(userId), userId)
                .flatMapMany(usuario -> vigentes(userId));
    }

    /** Bloquea al usuario antes: una renovación en curso termina primero y también se cierra. */
    @Transactional
    public Mono<Void> cerrar(UUID userId, UUID sesionId) {
        return exigir(usuarios.buscarPorIdBloqueando(userId), userId)
                .flatMap(usuario -> vigentes(userId).any(sesion -> sesion.id().equals(sesionId)))
                .flatMap(
                        existe ->
                                existe
                                        ? refreshTokens.revocarFamilia(sesionId)
                                        : Mono.error(SessionNotFoundException::new));
    }

    @Transactional
    public Mono<Void> cerrarTodas(UUID userId) {
        return exigir(usuarios.buscarPorIdBloqueando(userId), userId)
                .flatMap(usuario -> refreshTokens.revocarDelUsuario(userId));
    }

    private Flux<SesionVigente> vigentes(UUID userId) {
        return Flux.defer(() -> refreshTokens.vigentesDe(userId, OffsetDateTime.now(clock)));
    }

    private static Mono<AppUser> exigir(Mono<AppUser> usuario, UUID userId) {
        return usuario.switchIfEmpty(Mono.error(() -> new UserNotFoundException(userId)));
    }
}
