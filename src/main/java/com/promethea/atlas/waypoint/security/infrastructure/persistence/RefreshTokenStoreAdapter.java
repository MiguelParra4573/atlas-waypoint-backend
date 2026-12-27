package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.security.application.RefreshTokenStore;
import com.promethea.atlas.waypoint.security.application.SesionVigente;
import com.promethea.atlas.waypoint.security.domain.RefreshToken;
import io.r2dbc.spi.Readable;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class RefreshTokenStoreAdapter implements RefreshTokenStore {

    /**
     * Cada familia tiene como mucho un token sin usar: ese dice si la sesión sigue abierta y de
     * dónde viene; las fechas salen de la familia completa.
     */
    private static final String VIGENTES =
            """
            SELECT v.family_id, v.expires_at, v.ip, v.user_agent, f.inicio, f.actividad
            FROM refresh_token v
            CROSS JOIN LATERAL (
                SELECT min(created_at) AS inicio, max(created_at) AS actividad
                FROM refresh_token
                WHERE family_id = v.family_id
            ) f
            WHERE v.user_id = :userId
              AND v.used_at IS NULL
              AND v.revoked_at IS NULL
              AND v.expires_at > :ahora
            ORDER BY f.actividad DESC, v.family_id
            """;

    private final RefreshTokenRepository repositorio;
    private final DatabaseClient client;

    public RefreshTokenStoreAdapter(RefreshTokenRepository repositorio, DatabaseClient client) {
        this.repositorio = repositorio;
        this.client = client;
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

    @Override
    public Flux<SesionVigente> vigentesDe(UUID userId, OffsetDateTime ahora) {
        return client.sql(VIGENTES)
                .bind("userId", userId)
                .bind("ahora", ahora)
                .map(RefreshTokenStoreAdapter::aSesion)
                .all();
    }

    private static SesionVigente aSesion(Readable fila) {
        return new SesionVigente(
                Objects.requireNonNull(fila.get("family_id", UUID.class)),
                fecha(fila, "inicio"),
                fecha(fila, "actividad"),
                fecha(fila, "expires_at"),
                fila.get("ip", String.class),
                fila.get("user_agent", String.class));
    }

    private static OffsetDateTime fecha(Readable fila, String columna) {
        return Objects.requireNonNull(fila.get(columna, OffsetDateTime.class));
    }
}
