package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import com.promethea.atlas.waypoint.kpi.application.KpiService;
import com.promethea.atlas.waypoint.kpi.application.KpisProperties;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Controlador REST de P16: traduce {@code GET /kpis} a {@link KpiService}. */
@RestController
@RequestMapping("/kpis")
public class KpiController {

    private final KpiService service;
    private final KpisProperties propiedades;
    private final Clock reloj;

    public KpiController(KpiService service, KpisProperties propiedades, Clock reloj) {
        this.service = service;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @GetMapping
    @Operation(
            summary = "KPIs de la flota en un rango",
            description =
                    "Entregas a tiempo, km recorridos, tiempo detenido y utilización de la flota,"
                            + " entregas atrasadas y lo que dicen las alertas,"
                            + " calculados sobre el mismo rango [desde, hasta). Sin desde ni hasta,"
                            + " el día operativo actual en la zona configurada. El resultado puede"
                            + " venir de una caché de 30 s.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    @ApiResponse(
            responseCode = "422",
            description = "El rango termina antes de empezar o excede el máximo configurado")
    public Mono<KpisResponse> consultar(
            @Parameter(
                            description =
                                    "Inicio incluido (ISO-8601). Por defecto, hoy 00:00 en la zona")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    @Nullable OffsetDateTime desde,
            @Parameter(description = "Fin excluido (ISO-8601). Por defecto, ahora")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    @Nullable OffsetDateTime hasta) {
        RangoDeKpis rango =
                RangoDeKpis.resolver(
                        desde,
                        hasta,
                        Instant.now(reloj),
                        propiedades.zona(),
                        propiedades.rangoMaximo());
        return service.consultar(rango).map(KpisResponse::desde);
    }
}
