package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

/*
CLASE       VehicleController (controlador, infrastructure/rest)
PARA QUÉ    Expone por HTTP las cinco etapas de gestión de vehículos de la ficha P01.
SE USA EN   La pantalla de gestión de la Fase 5 y las pruebas de VehicleControllerTests.
ETAPAS      Crear, Actualizar, Cambiar estado, Desactivar, Consultar

ENDPOINT                              PERMISO        RESPUESTA
POST  /vehicles                       ADMIN, Fase 2  201 con Location /vehicles/{id} y
                                                     VehicleResponse; 422 por datos o placa
PUT   /vehicles/{id}                  ADMIN, Fase 2  200 con VehicleResponse; 404; 422
PATCH /vehicles/{id}/status           ADMIN, Fase 2  200 con VehicleResponse; 404; 409 si pasa de
                                                     ACTIVE a MAINTENANCE con entregas en
                                                     tránsito; 422 si la transición no se permite
POST  /vehicles/{id}/decommission     ADMIN, Fase 2  200 con VehicleResponse; 404; 409 con
                                                     entregas en tránsito; 422
GET   /vehicles?page=0&size=50        ADMIN, Fase 2  200 con VehiclePageResponse; nunca más de
                                                     200 filas

La ficha solo nombra POST /vehicles. Las otras cuatro rutas son la propuesta de este esqueleto:
confírmalas y anótalas en la ficha P01 antes de escribirlas. El retiro va como POST a una acción y
no como DELETE porque no borra la fila.

PASOS EN ORDEN
  1. Anotar con @RestController y @RequestMapping("/vehicles"), y recibir VehicleService por
     constructor.
  2. [Crear] Escribir crear(@Valid @RequestBody VehicleRequest): llama a service.crear, convierte
     con VehicleResponse.desde y responde ResponseEntity.created con la URI del id nuevo.
  3. [Actualizar] Escribir editar(@PathVariable UUID id, @Valid @RequestBody VehicleUpdateRequest).
  4. [Cambiar estado] Escribir cambiarEstado(@PathVariable UUID id,
     @Valid @RequestBody VehicleStatusRequest).
  5. [Desactivar] Escribir retirar(@PathVariable UUID id).
  6. [Consultar] Escribir listar(@RequestParam page con valor por defecto 0, @RequestParam size
     con valor por defecto 50): arma PageParams, que aplica el tope de 200, y convierte el
     resultado con VehiclePageResponse.desde.
  7. Documentar cada método para OpenAPI con @Operation y @ApiResponse por cada código de la tabla:
     springdoc-webflux ya está en el pom.xml y publica /v3/api-docs y /swagger-ui.html.

LISTO CUANDO
  VehicleControllerTests pasa contra Postgres real en Testcontainers con WebTestClient, y
  /v3/api-docs muestra las cinco rutas con sus códigos de respuesta.

PARA ENTENDER
  Patrón    Adaptador de entrada: traduce HTTP a llamadas del caso de uso y entidades a DTOs. Los
            errores no se atrapan aquí: los traduce ProblemDetailsHandler, en common.
  Hilos     Cada método devuelve un Mono sin suscribirse; WebFlux se suscribe en el event loop.
            Nada bloquea.
  Funciones Function en map(VehicleResponse::desde): referencia a método porque la lambda solo
            reenvía.
  Evita     Devolver Vehicle directamente (una regla de ArchUnit lo prohíbe), atrapar excepciones
            con try y catch, y poner reglas de negocio en el controlador.
*/
public class VehicleController {}
