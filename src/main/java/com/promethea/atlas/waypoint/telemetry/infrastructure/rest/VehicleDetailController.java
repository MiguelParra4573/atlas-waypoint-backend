package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.telemetry.application.DetalleDeVehiculoService;
import com.promethea.atlas.waypoint.telemetry.application.EstadosDeAlerta;
import com.promethea.atlas.waypoint.telemetry.domain.EstadoDeAlertaInvalidoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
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
                            + " trae truncated=true y originalPoints. distanceKm son los"
                            + " kilómetros del rango con un decimal, calculados antes de reducir."
                            + " gaps lista los cortes de señal (más de 2 minutos entre lecturas),"
                            + " que no suman distancia y cuyos puntos de borde no se reducen.")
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

    /** Devuelve la lista completa, o una página si la petición trae page o size. */
    @GetMapping("/alerts")
    @Operation(
            summary = "Alertas de un vehículo",
            description =
                    "Alertas abiertas y cerradas, de la más nueva a la más vieja. status filtra por"
                            + " OPEN (activas y reconocidas), ACTIVE, ACKNOWLEDGED o RESOLVED. Sin"
                            + " page ni size responde la lista completa; con alguno de los dos,"
                            + " responde {items, page, size, total}.")
    @ApiResponse(
            responseCode = "200",
            description = "La lista completa, o la página pedida",
            content =
                    @Content(
                            mediaType = "application/json",
                            schema =
                                    @Schema(
                                            oneOf = {
                                                VehicleAlertResponse[].class,
                                                VehicleAlertPageResponse.class
                                            })))
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    @ApiResponse(responseCode = "404", description = "El vehículo no existe")
    @ApiResponse(responseCode = "422", description = "El valor de status no existe")
    public Mono<Object> alertas(
            @PathVariable UUID id,
            @RequestParam(required = false) @Nullable String status,
            @RequestParam(required = false) @Nullable Integer page,
            @RequestParam(required = false) @Nullable Integer size) {
        EstadosDeAlerta estados = estados(status);
        if (page == null && size == null) {
            return service.alertas(id, estados)
                    .map(VehicleAlertResponse::desde)
                    .collectList()
                    .cast(Object.class);
        }
        PageParams pagina =
                new PageParams(
                        Objects.requireNonNullElse(page, 0), Objects.requireNonNullElse(size, 50));
        return service.alertas(id, estados, pagina).map(VehicleAlertPageResponse::desde);
    }

    private static EstadosDeAlerta estados(@Nullable String status) {
        if (status == null || status.isBlank()) {
            return EstadosDeAlerta.TODAS;
        }
        return Arrays.stream(EstadosDeAlerta.values())
                .filter(e -> e != EstadosDeAlerta.TODAS && e.name().equals(status))
                .findFirst()
                .orElseThrow(() -> new EstadoDeAlertaInvalidoException(status));
    }
}
