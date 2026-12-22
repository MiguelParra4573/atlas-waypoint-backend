package com.promethea.atlas.waypoint.common.auditoria.rest;

import com.fasterxml.jackson.annotation.JsonRawValue;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.common.auditoria.ConsultaDeAuditoria;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record AuditPageResponse(List<Item> items, int page, int size, long total) {

    public record Item(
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
            @Nullable @JsonRawValue String detail) {}

    static AuditPageResponse desde(PagedResult<ConsultaDeAuditoria.Fila> pagina) {
        return new AuditPageResponse(
                pagina.items().stream()
                        .map(
                                f ->
                                        new Item(
                                                f.id(),
                                                f.actorId(),
                                                f.actorEmail(),
                                                f.action(),
                                                f.entityType(),
                                                f.entityId(),
                                                f.httpMethod(),
                                                f.path(),
                                                f.status(),
                                                f.at(),
                                                f.detail()))
                        .toList(),
                pagina.page(),
                pagina.size(),
                pagina.total());
    }
}
