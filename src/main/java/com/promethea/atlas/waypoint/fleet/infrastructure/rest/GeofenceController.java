package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.GeofenceService;
import com.promethea.atlas.waypoint.fleet.application.OcupacionDeGeocercas;
import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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

    private final OcupacionDeGeocercas ocupacion;

    public GeofenceController(GeofenceService geofenceService, OcupacionDeGeocercas ocupacion) {
        this.geofenceService = geofenceService;
        this.ocupacion = ocupacion;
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
                        geofenceRequest.esGlobal(),
                        geofenceRequest.purpose() == null
                                ? null
                                : GeofencePurpose.valueOf(geofenceRequest.purpose()))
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
                .editar(
                        id,
                        geofenceUpdateRequest.name(),
                        geofenceUpdateRequest.vertices(),
                        geofenceUpdateRequest.speedLimitKmh(),
                        geofenceUpdateRequest.fleetWide(),
                        geofenceUpdateRequest.purpose() == null
                                ? null
                                : GeofencePurpose.valueOf(geofenceUpdateRequest.purpose()))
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

    @PostMapping("/geofences/{id}/reactivate")
    @Operation(
            summary = "Reactiva una geocerca",
            description = "Vuelve a activar una geocerca desactivada. Es idempotente.")
    @ApiResponse(responseCode = "200", description = "Geocerca reactivada con éxito")
    @ApiResponse(responseCode = "404", description = "Geocerca no encontrada")
    public Mono<ResponseEntity<GeofenceResponse>> reactivar(@PathVariable UUID id) {
        return geofenceService
                .reactivar(id)
                .map(
                        geofence ->
                                ResponseEntity.ok(
                                        GeofenceResponse.desde(
                                                geofence, geofenceService.poligono(geofence))));
    }

    @GetMapping("/geofences/{id}/vehicles")
    @Operation(
            summary = "Lista los vehículos de una geocerca",
            description =
                    "Vehículos con la geocerca asignada, por placa y paginados. Una geocerca"
                            + " global no lista a nadie: aplica a toda la flota.")
    @ApiResponse(responseCode = "200", description = "Página de vehículos asignados")
    @ApiResponse(responseCode = "404", description = "Geocerca no encontrada")
    public Mono<ResponseEntity<VehiclePageResponse>> vehiculos(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return geofenceService
                .vehiculosAsignados(id, new PageParams(page, size))
                .map(VehiclePageResponse::desde)
                .map(ResponseEntity::ok);
    }

    @DeleteMapping("/vehicles/{vehicleId}/geofences/{geofenceId}")
    @Operation(
            summary = "Quita una geocerca de un vehículo",
            description = "Desasigna la geocerca del vehículo. Es idempotente.")
    @ApiResponse(responseCode = "204", description = "Geocerca desasignada (o ya no estaba)")
    @ApiResponse(responseCode = "404", description = "Vehículo o geocerca no encontrados")
    public Mono<ResponseEntity<Void>> desasignar(
            @PathVariable UUID vehicleId, @PathVariable UUID geofenceId) {
        return geofenceService
                .desasignar(vehicleId, geofenceId)
                .then(Mono.just(ResponseEntity.noContent().build()));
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
            description =
                    "Lista paginada por nombre, filtrable por propósito. vehiclesInside cuenta los"
                            + " vehículos con señal reciente dentro de cada geocerca activa.")
    @ApiResponse(responseCode = "200", description = "Lista de geocercas obtenida con éxito")
    @ApiResponse(
            responseCode = "403",
            description = "Acceso denegado: el usuario no tiene permisos para listar geocercas")
    @ApiResponse(
            responseCode = "422",
            description = "Error de validación: parámetros de paginación o propósito inválidos")
    public Mono<ResponseEntity<GeofencePageResponse>> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) @Nullable String purpose) {
        return Mono.defer(
                        () -> {
                            String filtro = FiltroProposito.aFiltro(purpose);
                            return geofenceService.listar(
                                    new PageParams(page, size),
                                    filtro == null ? null : GeofencePurpose.valueOf(filtro));
                        })
                .flatMap(
                        result ->
                                ocupacion
                                        .contar(result.items())
                                        .map(
                                                dentro ->
                                                        GeofencePageResponse.desde(
                                                                result,
                                                                geofenceService::poligono,
                                                                dentro)))
                .map(ResponseEntity::ok);
    }
}
