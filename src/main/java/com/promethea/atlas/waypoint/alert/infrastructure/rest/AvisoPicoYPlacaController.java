package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.ConsultaDePicoYPlaca;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Controlador REST de P22: el aviso previo. La ruta cuelga de {@code /fleet} porque la usa la
 * torre, pero vive en alert, que es quien decide el pico y placa.
 */
@RestController
public class AvisoPicoYPlacaController {

    private final ConsultaDePicoYPlaca consulta;

    public AvisoPicoYPlacaController(ConsultaDePicoYPlaca consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/fleet/pico-y-placa")
    @Operation(
            summary = "Vehículos con pico y placa un día",
            description = "Sin date, hoy en Ecuador.")
    @ApiResponse(responseCode = "200", description = "Aviso del día.")
    @ApiResponse(responseCode = "422", description = "Fecha inválida.")
    public Mono<AvisoPicoYPlacaResponse> aviso(
            @RequestParam(required = false) @Nullable String date) {
        return consulta.del(date).map(AvisoPicoYPlacaResponse::desde);
    }
}
