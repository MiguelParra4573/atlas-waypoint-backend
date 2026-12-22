package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.DetalleDeVehiculoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Controlador REST de P12: lo que el panel pide al hacer clic en un vehículo. */
@RestController
@RequestMapping("/vehicles/{id}")
public class VehicleDetailController {

    private final DetalleDeVehiculoService service;

    public VehicleDetailController(DetalleDeVehiculoService service) {
        this.service = service;
    }

    @GetMapping("/detail")
    @Operation(
            summary = "Detalle de un vehículo",
            description =
                    "Ficha del vehículo, su última posición, su entrega activa y su conductor"
                            + " actual. Lo que falta viene nulo.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    @ApiResponse(responseCode = "404", description = "El vehículo no existe")
    public Mono<VehicleDetailResponse> detalle(@PathVariable UUID id) {
        return service.detalle(id).map(VehicleDetailResponse::desde);
    }

    @GetMapping("/track")
    @Operation(
            summary = "Recorrido de un vehículo",
            description =
                    "Puntos de la polilínea ordenados por la hora del dispositivo. Sin from ni to,"
                            + " las últimas 2 horas. Sin telemetría en el rango, 200 con la lista"
                            + " vacía. El rango máximo es 24 h (422 si lo excede); si hay más"
                            + " puntos que el tope se reducen con Douglas-Peucker y la respuesta"
                            + " trae truncated=true y originalPoints.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    @ApiResponse(responseCode = "404", description = "El vehículo no existe")
    @ApiResponse(responseCode = "422", description = "Rango invertido o demasiado amplio")
    public Mono<TrackResponse> recorrido(
            @PathVariable UUID id,
            @RequestParam(required = false) @Nullable OffsetDateTime from,
            @RequestParam(required = false) @Nullable OffsetDateTime to) {
        return service.recorrido(id, from, to).map(TrackResponse::desde);
    }

    @GetMapping("/alerts")
    @Operation(
            summary = "Alertas de un vehículo",
            description = "Alertas abiertas y cerradas, de la más nueva a la más vieja.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    @ApiResponse(responseCode = "404", description = "El vehículo no existe")
    public Flux<VehicleAlertResponse> alertas(@PathVariable UUID id) {
        return service.alertas(id).map(VehicleAlertResponse::desde);
    }
}
