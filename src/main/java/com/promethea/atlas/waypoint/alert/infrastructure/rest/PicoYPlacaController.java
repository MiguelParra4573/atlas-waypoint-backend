package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.ConfiguracionDePicoYPlaca;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Controlador REST de P22: la regla de pico y placa. Su ruta literal gana a {@code
 * /alert-rules/{type}}.
 */
@RestController
@RequestMapping("/alert-rules/pico-y-placa")
public class PicoYPlacaController {

    private final ConfiguracionDePicoYPlaca configuracion;

    public PicoYPlacaController(ConfiguracionDePicoYPlaca configuracion) {
        this.configuracion = configuracion;
    }

    @GetMapping
    @Operation(summary = "Configuración de pico y placa")
    @ApiResponse(responseCode = "200", description = "Configuración devuelta.")
    public Mono<PicoYPlacaResponse> ver() {
        return configuracion.actual().map(PicoYPlacaResponse::desde);
    }

    @PutMapping
    @Operation(
            summary = "Guardar la configuración de pico y placa",
            description = "Reemplaza todo de una vez; la detección la aplica sin reiniciar.")
    @ApiResponse(responseCode = "200", description = "Guardada.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos, con el campo.")
    public Mono<PicoYPlacaResponse> guardar(
            @Valid @RequestBody PicoYPlacaRequest cuerpo, @AuthenticationPrincipal Jwt jwt) {
        return configuracion
                .guardar(cuerpo.aCambio(), UUID.fromString(jwt.getSubject()))
                .map(PicoYPlacaResponse::desde);
    }
}
