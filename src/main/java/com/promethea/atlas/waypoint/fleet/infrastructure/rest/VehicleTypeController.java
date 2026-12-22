package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.VehicleTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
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

@RestController
@RequestMapping("/vehicle-types")
public class VehicleTypeController {

    private final VehicleTypeService service;

    public VehicleTypeController(VehicleTypeService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "Lista los tipos de vehículo",
            description = "El filtro active acepta true (por defecto), false o all.")
    @ApiResponse(responseCode = "200", description = "Lista paginada de tipos")
    @ApiResponse(responseCode = "422", description = "Filtro active inválido")
    public Mono<VehicleTypePageResponse> listar(
            @RequestParam(defaultValue = "true") String active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.defer(
                        () ->
                                service.listar(
                                        new PageParams(page, size), FiltroActivo.aFiltro(active)))
                .map(VehicleTypePageResponse::desde);
    }

    @PostMapping
    @Operation(summary = "Crea un tipo de vehículo")
    @ApiResponse(responseCode = "201", description = "Tipo creado")
    @ApiResponse(responseCode = "409", description = "El código o el nombre ya existen")
    @ApiResponse(responseCode = "422", description = "Datos inválidos")
    public Mono<ResponseEntity<VehicleTypeResponse>> crear(
            @Valid @RequestBody VehicleTypeRequest request) {
        return service.crear(request.code(), request.name())
                .map(VehicleTypeResponse::desde)
                .map(
                        tipo ->
                                ResponseEntity.created(URI.create("/vehicle-types/" + tipo.code()))
                                        .body(tipo));
    }

    @PutMapping("/{code}")
    @Operation(summary = "Cambia el nombre de un tipo de vehículo")
    @ApiResponse(responseCode = "200", description = "Tipo actualizado")
    @ApiResponse(responseCode = "404", description = "Tipo no encontrado")
    @ApiResponse(responseCode = "409", description = "El nombre es de otro tipo")
    public Mono<VehicleTypeResponse> editar(
            @PathVariable String code, @Valid @RequestBody VehicleTypeUpdateRequest request) {
        return service.editar(code, request.name()).map(VehicleTypeResponse::desde);
    }

    @PatchMapping("/{code}")
    @Operation(
            summary = "Da de baja o reactiva un tipo de vehículo",
            description = "Idempotente. Un tipo con vehículos sin retirar no se da de baja.")
    @ApiResponse(responseCode = "200", description = "Tipo actualizado")
    @ApiResponse(responseCode = "404", description = "Tipo no encontrado")
    @ApiResponse(responseCode = "409", description = "El tipo está en uso")
    public Mono<VehicleTypeResponse> cambiarActividad(
            @PathVariable String code, @Valid @RequestBody ActivoRequest request) {
        return service.cambiarActividad(code, request.active()).map(VehicleTypeResponse::desde);
    }
}
