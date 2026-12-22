package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import com.promethea.atlas.waypoint.kpi.application.KpiService;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import com.promethea.atlas.waypoint.kpi.domain.RangoInvalidoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.OffsetDateTime;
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

    public KpiController(KpiService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "KPIs de la flota en un rango",
            description =
                    "Entregas a tiempo, km recorridos, tiempo detenido y utilización de la flota,"
                            + " calculados sobre el mismo rango [desde, hasta). El resultado puede"
                            + " venir de una caché de 30 s.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    @ApiResponse(responseCode = "422", description = "El rango termina antes de empezar")
    public Mono<KpisResponse> consultar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    OffsetDateTime hasta) {
        // Sin decidir G-WPT-043: rango por defecto y largo máximo; por ahora los dos son
        // obligatorios.
        RangoDeKpis rango;
        try {
            rango = new RangoDeKpis(desde, hasta);
        } catch (IllegalArgumentException e) {
            throw new RangoInvalidoException(e.getMessage());
        }
        return service.consultar(rango).map(KpisResponse::desde);
    }
}
