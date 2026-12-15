package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import org.springframework.web.bind.annotation.RestController;

/*
ESQUELETO · AlertController
Qué es     Controlador REST de P15: el panel, el histórico de un vehículo y el reconocimiento.
Lo usan    El panel de alertas del frontend (Fase 5).
Declara    `@RestController public class AlertController`
Rutas      GET  /alerts?page&size                 200 AlertPageResponse          VER_OPERACION
           GET  /vehicles/{vehicleId}/alerts      200 lista de AlertResponse     VER_OPERACION
           POST /alerts/{id}/acknowledge          200 AlertResponse; 404; 409    RECONOCER_ALERTAS
Orden      Dentro del cuerpo: 1 campo y constructor, 2 abiertas, 3 historial, 4 reconocer.
Terminaste AlertControllerTests pasa entera, y las tres rutas tienen regla en SecurityConfig y
           fila en AuthorizationMatrixTests. Al terminar, borra este comentario.
Ojo        Cada método con @Operation y un @ApiResponse por cada código, como RoleController.
*/
@RestController
public class AlertController {

    /*
    1 · Campo y constructor
    Campos    private final AlertService service;
    */

    /*
    2 · abiertas
    Firma     @GetMapping("/alerts") public Mono<AlertPageResponse> abiertas(
                  @RequestParam(defaultValue = "0") int page,
                  @RequestParam(defaultValue = "50") int size)
    Hace      service.abiertas(new PageParams(page, size)).map(AlertPageResponse::desde).
    */

    /*
    3 · historial
    Firma     @GetMapping("/vehicles/{vehicleId}/alerts") public Flux<AlertResponse> historial(
                  @PathVariable UUID vehicleId)
    Hace      service.historial(vehicleId).map(AlertResponse::desde).
    */

    /*
    4 · reconocer
    Firma     @PostMapping("/alerts/{id}/acknowledge") public Mono<AlertResponse> reconocer(
                  @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt)
    Hace      1. UUID usuario: UUID.fromString(jwt.getSubject()). El subject es el id de app_user
                 que puso JwtTokenIssuer al iniciar sesión.
              2. service.reconocer(id, usuario).map(AlertResponse::desde).
    Concepto  @AuthenticationPrincipal. Spring pone en ese parámetro el token ya validado de quien
              hace la petición: no hace falta leer la cabecera a mano.
    Ojo       Un token sin subject, como los de TokensDePrueba.con, no tiene a quién atribuir el
              reconocimiento: las pruebas usan TokensDePrueba.deUsuario.
    */
}
