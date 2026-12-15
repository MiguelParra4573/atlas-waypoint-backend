package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.security.application.RefreshTokenStore;
import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class RefreshTokenStoreAdapter implements RefreshTokenStore {

    private final RefreshTokenRepository repositorio;

    public RefreshTokenStoreAdapter(RefreshTokenRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Mono<RefreshToken> guardar(RefreshToken token) {
        return repositorio.save(token);
    }

    @Override
    public Mono<RefreshToken> buscarPorHuella(String tokenHash) {
        return repositorio.findByTokenHash(tokenHash);
    }

    @Override
    public Mono<Boolean> marcarUsado(UUID id) {
        return repositorio.marcarUsado(id).map(filasAfectadas -> filasAfectadas == 1);
    }

    @Override
    public Mono<Void> revocarFamilia(UUID familyId) {
        return repositorio.revocarFamilia(familyId).then();
    }

    @Override
    public Mono<Void> revocarDelUsuario(UUID userId) {
        return repositorio.revocarDelUsuario(userId).then();
    }
}
