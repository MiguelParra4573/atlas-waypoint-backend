package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.GeofenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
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
public class GeofenceController {

    private final GeofenceService geofenceService;

    public GeofenceController(GeofenceService geofenceService) {
        this.geofenceService = geofenceService;
    }

    @PostMapping("/geofences")
    @Operation(
            summary = "Crea una geocerca",
            description = "Crea una geocerca y devuelve la respuesta con el polígono")
    @ApiResponse(responseCode = "201", description = "Geocerca creada con éxito")
    @ApiResponse(
            responseCode = "422",
            description =
                    "Error de validación: polígono inválido, nombre repetido o datos incorrectos")
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: el usuario no tiene permisos para crear geocercas")
    public Mono<ResponseEntity<GeofenceResponse>> crear(
            @Valid @RequestBody GeofenceRequest geofenceRequest) {
        return geofenceService
                .crear(
                        geofenceRequest.name(),
                        geofenceRequest.vertices(),
                        geofenceRequest.speedLimitKmh(),
                        geofenceRequest.esGlobal())
                .map(
                        geofence -> {
                            GeofenceResponse response =
                                    GeofenceResponse.desde(
                                            geofence, geofenceService.poligono(geofence));
                            return ResponseEntity.created(URI.create("/geofences/" + geofence.id()))
                                    .body(response);
                        });
    }

    @PutMapping("/geofences/{id}")
    @Operation(
            summary = "Actualiza una geocerca",
            description = "Actualiza los datos de una geocerca existente")
    @ApiResponse(responseCode = "200", description = "Geocerca actualizada con éxito")
    @ApiResponse(responseCode = "404", description = "Geocerca no encontrada")
    @ApiResponse(
            responseCode = "422",
            description =
                    "Error de validación: polígono inválido, nombre repetido o datos incorrectos")
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: el usuario no tiene permisos para actualizar geocercas")
    public Mono<ResponseEntity<GeofenceResponse>> editar(
            @PathVariable UUID id,
            @Valid @RequestBody GeofenceUpdateRequest geofenceUpdateRequest) {
        return geofenceService
                .editar(id, geofenceUpdateRequest.vertices(), geofenceUpdateRequest.speedLimitKmh())
                .map(
                        geofence -> {
                            GeofenceResponse response =
                                    GeofenceResponse.desde(
                                            geofence, geofenceService.poligono(geofence));
                            return ResponseEntity.ok(response);
                        });
    }

    @PostMapping("/geofences/{id}/deactivate")
    @Operation(summary = "Desactiva una geocerca", description = "Desactiva una geocerca existente")
    @ApiResponse(responseCode = "200", description = "Geocerca desactivada con éxito")
    @ApiResponse(responseCode = "404", description = "Geocerca no encontrada")
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: el usuario no tiene permisos para desactivar geocercas")
    public Mono<ResponseEntity<GeofenceResponse>> desactivar(@PathVariable UUID id) {
        return geofenceService
                .desactivar(id)
                .map(
                        geofence -> {
                            GeofenceResponse response =
                                    GeofenceResponse.desde(
                                            geofence, geofenceService.poligono(geofence));
                            return ResponseEntity.ok(response);
                        });
    }

    @PutMapping("/vehicles/{vehicleId}/geofences/{geofenceId}")
    @Operation(
            summary = "Asigna una geocerca a un vehículo",
            description = "Asigna una geocerca a un vehículo existente")
    @ApiResponse(responseCode = "200", description = "Geocerca asignada al vehículo con éxito")
    @ApiResponse(responseCode = "404", description = "Vehículo o geocerca no encontrados")
    @ApiResponse(
            responseCode = "403",
            description =
                    "Acceso denegado: el usuario no tiene permisos para asignar geocercas a"
                            + " vehículos")
    public Mono<ResponseEntity<Void>> asignar(
            @PathVariable UUID vehicleId, @PathVariable UUID geofenceId) {
        return geofenceService
                .asignar(vehicleId, geofenceId)
                .then(Mono.just(ResponseEntity.ok().build()));
    }

    @GetMapping("/geofences")
    @Operation(
            summary = "Lista geocercas",
            description = "Devuelve una lista paginada de geocercas")
    @ApiResponse(responseCode = "200", description = "Lista de geocercas obtenida con éxito")
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: el usuario no tiene permisos para listar geocercas")
    @ApiResponse(
            responseCode = "422",
            description = "Error de validación: parámetros de paginación inválidos")
    public Mono<ResponseEntity<GeofencePageResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return geofenceService
                .listar(new PageParams(page, size))
                .map(
                        result -> {
                            GeofencePageResponse response =
                                    GeofencePageResponse.desde(result, geofenceService::poligono);
                            return ResponseEntity.ok(response);
                        });
    }
}
