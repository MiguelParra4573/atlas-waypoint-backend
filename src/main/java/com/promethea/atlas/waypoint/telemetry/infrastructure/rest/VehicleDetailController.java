package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
ESQUELETO · VehicleDetailController
Qué es     Controlador REST de P12: lo que el panel pide al hacer clic en un vehículo.
Declara    `@RestController @RequestMapping("/vehicles/{id}") public class VehicleDetailController`
Rutas      GET /vehicles/{id}/detail                 200 VehicleDetailResponse; 404
           GET /vehicles/{id}/track?from=...&to=...  200 TrackResponse; 404; 422 rango inválido
           GET /vehicles/{id}/alerts                 200 lista de VehicleAlertResponse; 404
           Las tres: 401 sin sesión y 403 sin VER_OPERACION.
Orden      Dentro del cuerpo: 1 campos y constructor, 2 detalle, 3 recorrido, 4 alertas.
Terminaste VehicleDetailControllerTests pasa entera, y la regla de SecurityConfig y las filas de
           AuthorizationMatrixTests están escritas. Al terminar, borra este comentario.
Ojo        Cada método con @Operation y un @ApiResponse por código, como en VehicleController.
*/
@RestController
@RequestMapping("/vehicles/{id}")
public class VehicleDetailController {

    /*
    1 · Campos y constructor
    Campos    private final DetalleDeVehiculoService service;
    */

    /*
    2 · detalle
    Firma     @GetMapping("/detail") public Mono<VehicleDetailResponse> detalle(@PathVariable UUID id)
    Hace      service.detalle(id).map(VehicleDetailResponse::desde).
    */

    /*
    3 · recorrido
    Firma     @GetMapping("/track") public Mono<TrackResponse> recorrido(@PathVariable UUID id,
                  @RequestParam(required = false) @Nullable OffsetDateTime from,
                  @RequestParam(required = false) @Nullable OffsetDateTime to)
    Hace      service.recorrido(id, from, to).map(TrackResponse::desde).
    Pista     Spring lee las fechas en formato ISO, como ?from=2026-12-15T08:00:00Z. Si el texto no
              es una fecha, responde 400 solo.
    */

    /*
    4 · alertas
    Firma     @GetMapping("/alerts") public Flux<VehicleAlertResponse> alertas(@PathVariable UUID id)
    Hace      service.alertas(id).map(VehicleAlertResponse::desde).
    */
}
