package com.promethea.atlas.waypoint.common.auditoria;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Consulta paginada y de solo lectura de {@code audit_log}, la más reciente primero. */
@Component
public class ConsultaDeAuditoria {

    /**
     * Filtros opcionales; {@code desde} inclusive, {@code hasta} exclusive. {@code texto} se busca
     * solo en el correo del actor y en la referencia del detalle: ni en la ruta, que lleva
     * identificadores de sesión, ni en el resto del detalle.
     */
    public record Filtro(
            @Nullable String entityType,
            @Nullable UUID entityId,
            @Nullable UUID actorId,
            @Nullable OffsetDateTime desde,
            @Nullable OffsetDateTime hasta,
            @Nullable String accion,
            @Nullable String texto) {}

    public record Fila(
            UUID id,
            @Nullable UUID actorId,
            @Nullable String actorEmail,
            String action,
            String entityType,
            @Nullable UUID entityId,
            String httpMethod,
            String path,
            int status,
            OffsetDateTime at,
            @Nullable String detail) {}

    private final DatabaseClient client;

    public ConsultaDeAuditoria(DatabaseClient client) {
        this.client = client;
    }

    public Mono<PagedResult<Fila>> buscar(Filtro filtro, PageParams pagina) {
        List<String> condiciones = new ArrayList<>();
        List<Object[]> parametros = new ArrayList<>();
        agregar(condiciones, parametros, "entity_type = :tipo", "tipo", filtro.entityType());
        agregar(condiciones, parametros, "entity_id = :entidad", "entidad", filtro.entityId());
        agregar(condiciones, parametros, "actor_id = :actor", "actor", filtro.actorId());
        agregar(condiciones, parametros, "at >= :desde", "desde", filtro.desde());
        agregar(condiciones, parametros, "at < :hasta", "hasta", filtro.hasta());
        agregar(condiciones, parametros, "action = :accion", "accion", filtro.accion());
        // strpos y no LIKE: así % y _ son letras como las demás.
        agregar(
                condiciones,
                parametros,
                "(strpos(lower(unaccent(coalesce(actor_email, ''))), lower(unaccent(:texto))) > 0"
                        + " OR strpos(lower(unaccent(coalesce(detail ->> 'ref', ''))),"
                        + " lower(unaccent(:texto))) > 0)",
                "texto",
                filtro.texto());
        String where = condiciones.isEmpty() ? "" : " WHERE " + String.join(" AND ", condiciones);

        Mono<Long> total =
                conParametros(client.sql("SELECT count(*) AS n FROM audit_log" + where), parametros)
                        .map((fila, meta) -> Objects.requireNonNull(fila.get("n", Long.class)))
                        .one();
        var items =
                conParametros(
                                client.sql(
                                                """
                                                SELECT id, actor_id, actor_email, action, entity_type, entity_id,
                                                       http_method, path, status, at, detail::text AS detail
                                                FROM audit_log
                                                """
                                                        + where
                                                        + " ORDER BY at DESC, id LIMIT :limite"
                                                        + " OFFSET :desplazamiento")
                                        .bind("limite", pagina.size())
                                        .bind("desplazamiento", pagina.desplazamiento()),
                                parametros)
                        .map(
                                (fila, meta) ->
                                        new Fila(
                                                Objects.requireNonNull(fila.get("id", UUID.class)),
                                                fila.get("actor_id", UUID.class),
                                                fila.get("actor_email", String.class),
                                                Objects.requireNonNull(
                                                        fila.get("action", String.class)),
                                                Objects.requireNonNull(
                                                        fila.get("entity_type", String.class)),
                                                fila.get("entity_id", UUID.class),
                                                Objects.requireNonNull(
                                                        fila.get("http_method", String.class)),
                                                Objects.requireNonNull(
                                                        fila.get("path", String.class)),
                                                Objects.requireNonNull(
                                                        fila.get("status", Short.class)),
                                                Objects.requireNonNull(
                                                        fila.get("at", OffsetDateTime.class)),
                                                fila.get("detail", String.class)))
                        .all()
                        .collectList();
        return Mono.zip(items, total)
                .map(t -> new PagedResult<>(t.getT1(), pagina.page(), pagina.size(), t.getT2()));
    }

    private static void agregar(
            List<String> condiciones,
            List<Object[]> parametros,
            String condicion,
            String nombre,
            @Nullable Object valor) {
        if (valor != null) {
            condiciones.add(condicion);
            parametros.add(new Object[] {nombre, valor});
        }
    }

    private static DatabaseClient.GenericExecuteSpec conParametros(
            DatabaseClient.GenericExecuteSpec sql, List<Object[]> parametros) {
        DatabaseClient.GenericExecuteSpec actual = sql;
        for (Object[] p : parametros) {
            actual = actual.bind((String) p[0], p[1]);
        }
        return actual;
    }
}
