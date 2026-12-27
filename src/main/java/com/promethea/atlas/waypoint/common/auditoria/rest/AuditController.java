package com.promethea.atlas.waypoint.common.auditoria.rest;

import com.promethea.atlas.waypoint.common.FiltroInvalidoException;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.ParametrosDeFiltro;
import com.promethea.atlas.waypoint.common.auditoria.ConsultaDeAuditoria;
import io.swagger.v3.oas.annotations.Operation;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/audit")
public class AuditController {

    private static final Pattern ACCION = Pattern.compile("[A-Z_]{1,40}");

    private final ConsultaDeAuditoria consulta;

    public AuditController(ConsultaDeAuditoria consulta) {
        this.consulta = consulta;
    }

    @GetMapping
    @Operation(
            summary = "Consulta la auditoría",
            description =
                    "Lista paginada, la más reciente primero, de las acciones de configuración."
                            + " Filtros opcionales y combinables: entityType, entityId, actorId,"
                            + " action (CREAR, EDITAR, BAJA...), desde (incluido) y hasta"
                            + " (excluido) como instantes con zona, y q (trozo del correo del"
                            + " actor o de la referencia del detalle).")
    public Mono<AuditPageResponse> listar(
            @RequestParam(required = false) @Nullable String entityType,
            @RequestParam(required = false) @Nullable String entityId,
            @RequestParam(required = false) @Nullable String actorId,
            @RequestParam(required = false) @Nullable String desde,
            @RequestParam(required = false) @Nullable String hasta,
            @RequestParam(required = false) @Nullable String action,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.fromCallable(
                        () -> {
                            OffsetDateTime inicio = ParametrosDeFiltro.instante("desde", desde);
                            OffsetDateTime fin = ParametrosDeFiltro.instante("hasta", hasta);
                            if (inicio != null && fin != null && inicio.isAfter(fin)) {
                                throw new FiltroInvalidoException(
                                        "hasta",
                                        "La fecha inicial no puede ser posterior a la final.",
                                        String.valueOf(hasta));
                            }
                            return new ConsultaDeAuditoria.Filtro(
                                    ParametrosDeFiltro.texto("entityType", entityType),
                                    ParametrosDeFiltro.uuid("entityId", entityId),
                                    ParametrosDeFiltro.uuid("actorId", actorId),
                                    inicio,
                                    fin,
                                    accion(action),
                                    ParametrosDeFiltro.texto("q", q));
                        })
                .flatMap(filtro -> consulta.buscar(filtro, new PageParams(page, size)))
                .map(AuditPageResponse::desde);
    }

    /** Las acciones no son una lista cerrada: se exige la forma, y {@code all} no filtra. */
    private static @Nullable String accion(@Nullable String valor) {
        String texto = ParametrosDeFiltro.texto("action", valor);
        if (texto == null || "all".equalsIgnoreCase(texto)) {
            return null;
        }
        String accion = texto.toUpperCase(Locale.ROOT);
        if (!ACCION.matcher(accion).matches()) {
            throw new FiltroInvalidoException(
                    "action", "La acción del filtro no es válida.", texto);
        }
        return accion;
    }
}
