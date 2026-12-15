package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

/*
ESQUELETO · KpiController
Qué es     Controlador REST de P16: traduce GET /kpis a KpiService.
Lo usan    Las tarjetas del dashboard, en el frontend (Fase 5).
Declara    `@RestController @RequestMapping("/kpis") public class KpiController`
Rutas      GET /kpis?desde=...&hasta=...  200 KpisResponse; 401 sin token; 403 sin VER_OPERACION;
                                          422 si el rango termina antes de empezar
Orden      Dentro del cuerpo: 1 campo y constructor, 2 consultar.
Terminaste KpiControllerTests pasa entera. Al terminar, borra este comentario.
Ojo        La ruta necesita su regla en SecurityConfig y su fila en AuthorizationMatrixTests: sin
           ellas, denyAll la deja en 403 y ningunaRutaQuedaFueraDeLaMatriz falla.
*/
public class KpiController {

    /*
    1 · Campo y constructor
    Campos    private final KpiService service;
    */

    /*
    2 · consultar
    Firma     @GetMapping public Mono<KpisResponse> consultar(
                  @RequestParam OffsetDateTime desde, @RequestParam OffsetDateTime hasta)
    Hace      new RangoDeKpis(desde, hasta), service.consultar(rango) y .map(KpisResponse::desde).
    Sin decidir G-WPT-043: el rango por defecto, para que el dashboard pida GET /kpis sin
              parámetros (la propuesta es el día operativo). Hasta decidirlo, los dos son
              obligatorios.
    Ojo       Un rango al revés lanza IllegalArgumentException en RangoDeKpis: conviértela en 422
              con una BusinessRuleException, como las del resto de la API; si no, sale 500.
    Pista     Con @Operation y un @ApiResponse por código, como UserController.
    */
}
