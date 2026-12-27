package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface RefreshTokenStore {

    Mono<RefreshToken> guardar(RefreshToken refreshToken);

    Mono<RefreshToken> buscarPorHuella(String tokenHash);

    Mono<Boolean> marcarUsado(UUID id);

    Mono<Void> revocarFamilia(UUID familyId);

    Mono<Void> revocarDelUsuario(UUID userId);

    /** Las sesiones que a esa hora aún se pueden renovar, la de actividad más reciente primero. */
    Flux<SesionVigente> vigentesDe(UUID userId, OffsetDateTime ahora);
}
