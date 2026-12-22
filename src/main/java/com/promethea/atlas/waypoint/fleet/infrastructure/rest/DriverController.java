package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.application.DriverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/drivers")
public class DriverController {

    private final DriverService service;

    public DriverController(DriverService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(
            summary = "Crea un nuevo conductor",
            description = "Crea un nuevo conductor en el sistema.")
    @ApiResponse(responseCode = "201", description = "Conductor creado exitosamente")
    @ApiResponse(responseCode = "422", description = "Datos inválidos o documento repetido")
    public Mono<ResponseEntity<DriverResponse>> crear(@Valid @RequestBody DriverRequest request) {
        return service.crear(request.fullName(), request.document())
                .flatMap(service::conVehiculo)
                .map(DriverResponse::desde)
                .map(
                        driver ->
                                ResponseEntity.created(URI.create("/drivers/" + driver.id()))
                                        .body(driver));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Edita un conductor",
            description = "Cambia el nombre y el documento de un conductor existente.")
    @ApiResponse(responseCode = "200", description = "Conductor actualizado")
    @ApiResponse(responseCode = "404", description = "Conductor no encontrado")
    @ApiResponse(
            responseCode = "422",
            description = "Datos inválidos o documento de otro conductor")
    public Mono<ResponseEntity<DriverResponse>> editar(
            @PathVariable UUID id, @Valid @RequestBody DriverRequest request) {
        return service.editar(id, request.fullName(), request.document())
                .flatMap(service::conVehiculo)
                .map(DriverResponse::desde)
                .map(ResponseEntity::ok);
    }

    @PostMapping("/{id}/deactivate")
    @Operation(
            summary = "Desactiva un conductor",
            description =
                    "Da de baja al conductor y libera su asignación vigente. Es idempotente y"
                            + " conserva el histórico.")
    @ApiResponse(responseCode = "200", description = "Conductor desactivado")
    @ApiResponse(responseCode = "404", description = "Conductor no encontrado")
    public Mono<ResponseEntity<DriverResponse>> desactivar(@PathVariable UUID id) {
        return service.desactivar(id)
                .flatMap(service::conVehiculo)
                .map(DriverResponse::desde)
                .map(ResponseEntity::ok);
    }

    @PostMapping("/{id}/reactivate")
    @Operation(
            summary = "Reactiva un conductor",
            description = "Vuelve a habilitar a un conductor dado de baja. Es idempotente.")
    @ApiResponse(responseCode = "200", description = "Conductor reactivado")
    @ApiResponse(responseCode = "404", description = "Conductor no encontrado")
    public Mono<ResponseEntity<DriverResponse>> reactivar(@PathVariable UUID id) {
        return service.reactivar(id)
                .flatMap(service::conVehiculo)
                .map(DriverResponse::desde)
                .map(ResponseEntity::ok);
    }

    @GetMapping
    @Operation(
            summary = "Lista los conductores",
            description =
                    "Obtiene una lista paginada de conductores; el filtro opcional active"
                            + " restringe a activos o inactivos.")
    @ApiResponse(responseCode = "200", description = "Lista de conductores obtenida exitosamente.")
    public Mono<ResponseEntity<DriverPageResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) @Nullable Boolean active) {
        return service.listar(new PageParams(page, size), active)
                .flatMap(
                        pagina ->
                                service.conVehiculos(pagina.items())
                                        .map(
                                                items ->
                                                        new PagedResult<>(
                                                                items,
                                                                pagina.page(),
                                                                pagina.size(),
                                                                pagina.total())))
                .map(DriverPageResponse::desde)
                .map(ResponseEntity::ok);
    }
}
