package com.promethea.atlas.waypoint.common.auditoria;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Inserta filas de {@code audit_log}. El correo del actor se toma de {@code app_user} en el mismo
 * INSERT, y un actor que no exista queda nulo en vez de romper la clave foránea.
 */
@Component
public class RegistroDeAuditoria {

    private final DatabaseClient client;

    public RegistroDeAuditoria(DatabaseClient client) {
        this.client = client;
    }

    public Mono<Void> registrar(
            @Nullable UUID actor, AccionAuditada accion, String metodo, String ruta, int estado) {
        return registrar(actor, accion, List.of(), metodo, ruta, estado);
    }

    /** {@code entidades}: las que guardó una petición sobre varias; van en el detalle. */
    public Mono<Void> registrar(
            @Nullable UUID actor,
            AccionAuditada accion,
            List<UUID> entidades,
            String metodo,
            String ruta,
            int estado) {
        String detalle = detalle(accion.referencia(), entidades);
        DatabaseClient.GenericExecuteSpec sql =
                client.sql(
                        """
                        INSERT INTO audit_log
                            (actor_id, actor_email, action, entity_type, entity_id,
                             http_method, path, status, detail)
                        VALUES
                            ((SELECT id FROM app_user WHERE id = :actor),
                             (SELECT email FROM app_user WHERE id = :actor),
                             :accion, :tipo, :entidad, :metodo, :ruta, :estado,
                             CAST(:detalle AS jsonb))
                        """);
        sql = bindNulable(sql, "actor", actor, UUID.class);
        sql = bindNulable(sql, "entidad", accion.entityId(), UUID.class);
        sql = bindNulable(sql, "detalle", detalle, String.class);
        return sql.bind("accion", accion.accion())
                .bind("tipo", accion.entityType())
                .bind("metodo", metodo)
                .bind("ruta", ruta.length() > 300 ? ruta.substring(0, 300) : ruta)
                .bind("estado", (short) estado)
                .then();
    }

    private static @Nullable String detalle(@Nullable String referencia, List<UUID> entidades) {
        List<String> campos = new ArrayList<>();
        if (referencia != null) {
            campos.add("\"ref\":\"" + referencia + "\"");
        }
        if (!entidades.isEmpty()) {
            campos.add(
                    entidades.stream()
                            .map(id -> "\"" + id + "\"")
                            .collect(Collectors.joining(",", "\"ids\":[", "]")));
        }
        return campos.isEmpty() ? null : "{" + String.join(",", campos) + "}";
    }

    private static <T> DatabaseClient.GenericExecuteSpec bindNulable(
            DatabaseClient.GenericExecuteSpec sql,
            String nombre,
            @Nullable T valor,
            Class<T> tipo) {
        return valor == null ? sql.bindNull(nombre, tipo) : sql.bind(nombre, valor);
    }
}
