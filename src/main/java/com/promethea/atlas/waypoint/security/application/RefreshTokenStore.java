package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import java.util.UUID;
import reactor.core.publisher.Mono;

public interface RefreshTokenStore {

    Mono<RefreshToken> guardar(RefreshToken refreshToken);

    Mono<RefreshToken> buscarPorHuella(String tokenHash);

    Mono<Boolean> marcarUsado(UUID id);

    Mono<Void> revocarFamilia(UUID familyId);

    Mono<Void> revocarDelUsuario(UUID userId);
}
