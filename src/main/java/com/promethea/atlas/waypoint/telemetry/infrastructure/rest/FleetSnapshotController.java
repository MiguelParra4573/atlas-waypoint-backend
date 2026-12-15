package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
ESQUELETO · FleetSnapshotController
Qué es     Controlador REST de P10: la foto de la flota para el mapa.
Lo usan    La torre de control de la Fase 5, antes de abrir el stream de P11.
Declara    `@RestController @RequestMapping("/fleet") public class FleetSnapshotController`
Rutas      GET /fleet/snapshot  200 con el arreglo de últimas posiciones; 401 sin token;
                                403 sin VER_OPERACION
Orden      Dentro del cuerpo: 1 campo y constructor, 2 snapshot.
Terminaste FleetSnapshotControllerTests pasa entera. Al terminar, borra este comentario.
Ojo        La ruta no tiene regla en SecurityConfig: hasta que la agregues, denyAll la responde con
           403 para todos.
*/
@RestController
@RequestMapping("/fleet")
public class FleetSnapshotController {

    /*
    1 · Campo y constructor
    Campos    private final SnapshotDeFlota snapshot;
    */

    /*
    2 · snapshot
    Firma     @GetMapping("/snapshot") public Mono<List<UltimaPosicionResponse>> snapshot()
    Hace      snapshot.snapshot() y convierte cada una con UltimaPosicionResponse.desde.
    Pista     .map(lista -> lista.stream().map(UltimaPosicionResponse::desde).toList())
    Ojo       Con @Operation y un @ApiResponse por cada código de Rutas, como UserController.
    Por qué   Mono de lista y no Flux: el cliente quiere la foto entera de una vez, y el objetivo
              de menos de 50 ms con 100 vehículos se mide sobre la respuesta completa.
    */
}
