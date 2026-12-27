package com.promethea.atlas.waypoint.common.auditoria.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.auditoria.ConsultaDeAuditoria;
import io.swagger.v3.oas.annotations.Operation;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/audit")
public class AuditController {

    private final ConsultaDeAuditoria consulta;

    public AuditController(ConsultaDeAuditoria consulta) {
        this.consulta = consulta;
    }

    @GetMapping
    @Operation(
            summary = "Consulta la auditoría",
            description =
                    "Lista paginada, la más reciente primero, de las acciones de configuración."
                            + " Filtros opcionales por entidad, actor y rango de fechas.")
    public Mono<AuditPageResponse> listar(
            @RequestParam(required = false) @Nullable String entityType,
            @RequestParam(required = false) @Nullable UUID entityId,
            @RequestParam(required = false) @Nullable UUID actorId,
            @RequestParam(required = false) @Nullable OffsetDateTime desde,
            @RequestParam(required = false) @Nullable OffsetDateTime hasta,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            return Mono.error(
                    new ResponseStatusException(
                            HttpStatus.UNPROCESSABLE_CONTENT,
                            "La fecha inicial no puede ser posterior a la final."));
        }
        return consulta.buscar(
                        new ConsultaDeAuditoria.Filtro(entityType, entityId, actorId, desde, hasta),
                        new PageParams(page, size))
                .map(AuditPageResponse::desde);
    }
}
