package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.GuiaDeConexion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Cuelga de {@code /gps-devices} y lleva sus permisos, pero vive en telemetry porque lo que cuenta
 * es la configuración de la ingesta.
 */
@RestController
public class GuiaDeConexionController {

    private final GuiaDeConexion guia;

    public GuiaDeConexionController(GuiaDeConexion guia) {
        this.guia = guia;
    }

    @GetMapping("/gps-devices/connection-guide")
    @Operation(
            summary = "Datos para conectar un celular o un GPS físico",
            description =
                    "La URL para los celulares (vacía si no se configuró) y el servidor y los"
                            + " puertos de la pasarela por marca. gateway.enabled es falso si"
                            + " falta el servidor público o el secreto.")
    @ApiResponse(responseCode = "200", description = "Guía de conexión")
    public Mono<GuiaDeConexionResponse> guia() {
        return Mono.fromSupplier(() -> GuiaDeConexionResponse.desde(guia.actual()));
    }
}
