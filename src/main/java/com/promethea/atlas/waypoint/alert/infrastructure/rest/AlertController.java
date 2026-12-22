package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.common.PageParams;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Controlador REST de P15: el panel, el histórico de un vehículo y el reconocimiento. */
@RestController
public class AlertController {

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    @GetMapping("/alerts")
    @Operation(
            summary = "Panel de alertas",
            description = "Devuelve una página de las alertas abiertas, las más nuevas primero.")
    @ApiResponse(responseCode = "200", description = "Página de alertas devuelta correctamente.")
    public Mono<AlertPageResponse> abiertas(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return service.abiertas(new PageParams(page, size)).map(AlertPageResponse::desde);
    }

    @GetMapping("/vehicles/{vehicleId}/alerts")
    @Operation(
            summary = "Histórico de alertas de un vehículo",
            description = "Devuelve todas las alertas del vehículo, abiertas y cerradas.")
    @ApiResponse(responseCode = "200", description = "Histórico devuelto correctamente.")
    public Flux<AlertResponse> historial(@PathVariable UUID vehicleId) {
        return service.historial(vehicleId).map(AlertResponse::desde);
    }

    @PostMapping("/alerts/{id}/acknowledge")
    @Operation(
            summary = "Reconocer una alerta",
            description = "Deja constancia de quién vio la alerta; la alerta sigue abierta.")
    @ApiResponse(responseCode = "200", description = "Alerta reconocida correctamente.")
    @ApiResponse(responseCode = "404", description = "La alerta no existe.")
    @ApiResponse(responseCode = "409", description = "La alerta ya estaba reconocida o resuelta.")
    public Mono<AlertResponse> reconocer(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        UUID usuario = UUID.fromString(jwt.getSubject());
        return service.reconocer(id, usuario).map(AlertResponse::desde);
    }
}
