package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.ParametrosDeFiltro;
import com.promethea.atlas.waypoint.fleet.application.CambioDeExencion;
import com.promethea.atlas.waypoint.fleet.application.VehicleService;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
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
        ExemptionDto exencion = request.picoPlacaExemption();
        return Mono.defer(
                        () ->
                                vehicleService.crear(
                                        request.plate(),
                                        request.type(),
                                        request.capacityKg(),
                                        exencion == null ? null : exencion.aDatos()))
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
    @ApiResponse(responseCode = "409", description = "La placa nueva pertenece a otro vehículo.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos.")
    public Mono<ResponseEntity<VehicleResponse>> editar(
            @PathVariable UUID id, @Valid @RequestBody VehicleUpdateRequest request) {
        return Mono.defer(
                        () ->
                                vehicleService.editar(
                                        id,
                                        request.plate(),
                                        request.type(),
                                        request.capacityKg(),
                                        cambioDe(request.picoPlacaExemption())))
                .map(VehicleResponse::desde)
                .map(ResponseEntity::ok);
    }

    // Optional nulo = campo ausente del JSON; vacío = llegó null.
    @SuppressWarnings("NullableOptional")
    private static @Nullable CambioDeExencion cambioDe(@Nullable Optional<ExemptionDto> campo) {
        return campo == null
                ? null
                : new CambioDeExencion(campo.map(ExemptionDto::aDatos).orElse(null));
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
            description =
                    "Lista los vehículos por placa, con paginación. Sin status, los operativos"
                            + " (todos menos retirados); con status, solo ese estado. Filtros"
                            + " opcionales y combinables: q (trozo de placa, sin distinguir"
                            + " mayúsculas ni guiones), type (código del tipo) y picoPlacaExempt"
                            + " (true o false según haya una exención vigente hoy).")
    @ApiResponse(responseCode = "200", description = "Lista de vehículos obtenida exitosamente.")
    @ApiResponse(responseCode = "422", description = "Algún filtro tiene un valor no válido.")
    public Mono<ResponseEntity<VehiclePageResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) @Nullable String status,
            @RequestParam(required = false) @Nullable String q,
            @RequestParam(required = false) @Nullable String type,
            @RequestParam(required = false) @Nullable String picoPlacaExempt) {
        return Mono.defer(
                        () -> {
                            VehicleStatusDto estado =
                                    ParametrosDeFiltro.opcion(
                                            VehicleStatusDto.class, "status", status);
                            return vehicleService.listar(
                                    estado == null ? null : VehicleStatus.valueOf(estado.name()),
                                    ParametrosDeFiltro.texto("q", q),
                                    ParametrosDeFiltro.texto("type", type),
                                    ParametrosDeFiltro.siNo("picoPlacaExempt", picoPlacaExempt),
                                    new PageParams(page, size));
                        })
                .map(VehiclePageResponse::desde)
                .map(ResponseEntity::ok);
    }
}
