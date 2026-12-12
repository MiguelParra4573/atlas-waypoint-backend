package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.DriverAssignmentService;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
public class DriverAssignmentController {

    private final DriverAssignmentService service;

    public DriverAssignmentController(DriverAssignmentService service) {
        this.service = service;
    }

    @PutMapping("/drivers/{id}/vehicle")
    @Operation(
            summary = "Asigna un vehículo a un conductor",
            description = "Asigna un vehículo a un conductor en el sistema.")
    @ApiResponse(responseCode = "200", description = "Asignación realizada exitosamente.")
    @ApiResponse(responseCode = "404", description = "Conductor o vehículo no encontrado.")
    @ApiResponse(
            responseCode = "422",
            description = "El vehículo no es operativo o el periodo es inválido.")
    public Mono<ResponseEntity<AssignmentResponse>> asignar(
            @PathVariable UUID id, @Valid @RequestBody AssignmentRequest request) {
        return service.asignar(id, request.vehicleId(), request.startedAt())
                .map(AssignmentResponse::desde)
                .map(ResponseEntity::ok);
    }

    @PostMapping("/drivers/{id}/release")
    @Operation(
            summary = "Libera un vehículo asignado a un conductor",
            description = "Libera un vehículo asignado a un conductor en el sistema.")
    @ApiResponse(responseCode = "200", description = "Liberación realizada exitosamente.")
    @ApiResponse(responseCode = "404", description = "No se encontró el conductor.")
    @ApiResponse(responseCode = "409", description = "No hay asignación vigente para liberar.")
    @ApiResponse(responseCode = "422", description = "El periodo de liberación es inválido.")
    public Mono<ResponseEntity<AssignmentResponse>> liberar(
            @PathVariable UUID id,
            @RequestBody(required = false) @Nullable ReleaseRequest request) {
        return service.liberar(id, request == null ? null : request.endedAt())
                .map(AssignmentResponse::desde)
                .map(ResponseEntity::ok);
    }

    @GetMapping("/vehicles/{id}/driver")
    @Operation(
            summary = "Consulta el conductor asignado a un vehículo",
            description = "Consulta el conductor asignado a un vehículo en el sistema.")
    @ApiResponse(responseCode = "200", description = "Consulta realizada exitosamente.")
    @ApiResponse(
            responseCode = "404",
            description =
                    "No se encontró un conductor asignado para el vehículo en el momento"
                            + " especificado.")
    public Mono<ResponseEntity<AssignmentResponse>> conductor(
            @PathVariable UUID id, @RequestParam(required = false) @Nullable OffsetDateTime at) {
        Mono<DriverAssignment> asignacion =
                at == null ? service.actual(id) : service.vigenteEn(id, at);
        return asignacion
                .map(AssignmentResponse::desde)
                .map(ResponseEntity::ok)
                .defaultIfEmpty(ResponseEntity.notFound().build());
    }
}
