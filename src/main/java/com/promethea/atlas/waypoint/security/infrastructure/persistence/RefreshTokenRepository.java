package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public interface RefreshTokenRepository extends ReactiveCrudRepository<RefreshToken, UUID> {

    Mono<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query(
            "UPDATE refresh_token SET used_at = now() WHERE id = :id AND used_at IS NULL AND"
                    + " revoked_at IS NULL")
    Mono<Integer> marcarUsado(UUID id);

    @Modifying
    @Query(
            "UPDATE refresh_token SET revoked_at = now() WHERE family_id = :familyId AND revoked_at"
                    + " IS NULL")
    Mono<Integer> revocarFamilia(UUID familyId);

    @Modifying
    @Query(
            "UPDATE refresh_token SET revoked_at = now() WHERE user_id = :userId AND revoked_at IS"
                    + " NULL")
    Mono<Integer> revocarDelUsuario(UUID userId);
}
