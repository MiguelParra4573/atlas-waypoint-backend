package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.VehicleService;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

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
@RestController
@RequestMapping("/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping
    @Operation(summary = "Crear un vehículo", description = "Crea un nuevo vehículo en el sistema.")
    @ApiResponse(responseCode = "201", description = "Vehículo creado exitosamente.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos o placa duplicada.")
    public Mono<ResponseEntity<VehicleResponse>> crear(@Valid @RequestBody VehicleRequest request) {
        return vehicleService
                .crear(request.plate(), request.type(), request.capacityKg())
                .map(VehicleResponse::desde)
                .map(
                        vehicleResponse ->
                                ResponseEntity.created(
                                                URI.create("/vehicles/" + vehicleResponse.id()))
                                        .body(vehicleResponse));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Actualizar un vehículo",
            description = "Actualiza la información de un vehículo existente.")
    @ApiResponse(responseCode = "200", description = "Vehículo actualizado exitosamente.")
    @ApiResponse(responseCode = "404", description = "Vehículo no encontrado.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos.")
    public Mono<ResponseEntity<VehicleResponse>> editar(
            @PathVariable UUID id, @Valid @RequestBody VehicleUpdateRequest request) {
        return vehicleService
                .editar(id, request.type(), request.capacityKg())
                .map(VehicleResponse::desde)
                .map(ResponseEntity::ok);
    }

    @PatchMapping("/{id}/status")
    @Operation(
            summary = "Cambiar estado de un vehículo",
            description = "Cambia el estado de un vehículo existente.")
    @ApiResponse(responseCode = "200", description = "Estado del vehículo cambiado exitosamente.")
    @ApiResponse(responseCode = "404", description = "Vehículo no encontrado.")
    @ApiResponse(
            responseCode = "409",
            description = "No se puede cambiar el estado debido a entregas en tránsito.")
    @ApiResponse(responseCode = "422", description = "Transición de estado no permitida.")
    public Mono<ResponseEntity<VehicleResponse>> cambiarEstado(
            @PathVariable UUID id, @Valid @RequestBody VehicleStatusRequest request) {
        return vehicleService
                .cambiarEstado(id, VehicleStatus.valueOf(request.status().name()))
                .map(VehicleResponse::desde)
                .map(ResponseEntity::ok);
    }

    @PostMapping("/{id}/decommission")
    @Operation(summary = "Desactivar un vehículo", description = "Desactiva un vehículo existente.")
    @ApiResponse(responseCode = "200", description = "Vehículo desactivado exitosamente.")
    @ApiResponse(responseCode = "404", description = "Vehículo no encontrado.")
    @ApiResponse(
            responseCode = "409",
            description = "No se puede desactivar debido a entregas en tránsito.")
    @ApiResponse(
            responseCode = "422",
            description = "Transición no permitida: un vehículo ACTIVO no se retira directo.")
    public Mono<ResponseEntity<VehicleResponse>> retirar(@PathVariable UUID id) {
        return vehicleService.retirar(id).map(VehicleResponse::desde).map(ResponseEntity::ok);
    }

    @GetMapping
    @Operation(
            summary = "Consultar vehículos",
            description = "Lista los vehículos existentes con paginación.")
    @ApiResponse(responseCode = "200", description = "Lista de vehículos obtenida exitosamente.")
    public Mono<ResponseEntity<VehiclePageResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return vehicleService
                .listar(new PageParams(page, size))
                .map(VehiclePageResponse::desde)
                .map(ResponseEntity::ok);
    }
}
