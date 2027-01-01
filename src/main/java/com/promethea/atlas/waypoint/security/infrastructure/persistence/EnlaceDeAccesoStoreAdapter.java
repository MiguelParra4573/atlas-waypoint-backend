package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import com.promethea.atlas.waypoint.security.application.EnlaceDeAccesoStore;
import com.promethea.atlas.waypoint.security.domain.EnlaceDeAcceso;
import io.r2dbc.spi.Readable;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class EnlaceDeAccesoStoreAdapter implements EnlaceDeAccesoStore {

    private final DatabaseClient client;

    public EnlaceDeAccesoStoreAdapter(DatabaseClient client) {
        this.client = client;
    }

    /** En una sola sentencia: dos solicitudes a la vez no envían dos correos. */
    @Override
    public Mono<Boolean> reemplazar(EnlaceDeAcceso enlace, OffsetDateTime limite) {
        return client.sql(
                        """
                        INSERT INTO access_link
                            (user_id, token_hash, credential_hash, expires_at, created_at)
                        VALUES (:usuario, :token, :credencial, :vence, :creado)
                        ON CONFLICT (user_id) DO UPDATE
                        SET token_hash = excluded.token_hash,
                            credential_hash = excluded.credential_hash,
                            expires_at = excluded.expires_at,
                            created_at = excluded.created_at
                        WHERE access_link.created_at <= :limite
                        """)
                .bind("usuario", enlace.userId())
                .bind("token", enlace.tokenHash())
                .bind("credencial", enlace.credentialHash())
                .bind("vence", enlace.expiresAt())
                .bind("creado", enlace.createdAt())
                .bind("limite", limite)
                .fetch()
                .rowsUpdated()
                .map(filas -> filas == 1);
    }

    @Override
    public Mono<EnlaceDeAcceso> buscarPorHuella(String tokenHash) {
        return client.sql("SELECT * FROM access_link WHERE token_hash = :token")
                .bind("token", tokenHash)
                .map(EnlaceDeAccesoStoreAdapter::aEnlace)
                .one();
    }

    private static EnlaceDeAcceso aEnlace(Readable fila) {
        return new EnlaceDeAcceso(
                valor(fila, "user_id", UUID.class),
                valor(fila, "token_hash", String.class),
                valor(fila, "credential_hash", String.class),
                valor(fila, "expires_at", OffsetDateTime.class),
                valor(fila, "created_at", OffsetDateTime.class));
    }

    private static <T> T valor(Readable fila, String columna, Class<T> tipo) {
        return Objects.requireNonNull(fila.get(columna, tipo));
    }
}
