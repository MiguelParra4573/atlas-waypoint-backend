package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.GpsDeviceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/gps-devices")
public class GpsDeviceController {

    private final GpsDeviceService service;

    public GpsDeviceController(GpsDeviceService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "Lista los dispositivos GPS",
            description = "Filtros: vehicleId y active (true por defecto, false o all).")
    @ApiResponse(responseCode = "200", description = "Lista paginada de dispositivos")
    @ApiResponse(responseCode = "422", description = "Filtro active inválido")
    public Mono<GpsDevicePageResponse> listar(
            @RequestParam(required = false) @Nullable UUID vehicleId,
            @RequestParam(defaultValue = "true") String active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.defer(
                        () ->
                                service.listar(
                                        vehicleId,
                                        FiltroActivo.aFiltro(active),
                                        new PageParams(page, size)))
                .map(GpsDevicePageResponse::desde);
    }

    @PostMapping
    @Operation(summary = "Registra un dispositivo GPS")
    @ApiResponse(responseCode = "201", description = "Dispositivo registrado, libre y activo")
    @ApiResponse(responseCode = "409", description = "El IMEI ya existe")
    @ApiResponse(responseCode = "422", description = "IMEI o modelo inválidos")
    public Mono<ResponseEntity<GpsDeviceResponse>> registrar(
            @Valid @RequestBody GpsDeviceRequest request) {
        return service.registrar(request.imei(), request.model())
                .map(GpsDeviceResponse::desde)
                .map(d -> ResponseEntity.created(URI.create("/gps-devices/" + d.id())).body(d));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita IMEI y modelo de un dispositivo")
    @ApiResponse(responseCode = "200", description = "Dispositivo actualizado")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    @ApiResponse(responseCode = "409", description = "El IMEI es de otro dispositivo")
    public Mono<GpsDeviceResponse> editar(
            @PathVariable UUID id, @Valid @RequestBody GpsDeviceRequest request) {
        return service.editar(id, request.imei(), request.model()).map(GpsDeviceResponse::desde);
    }

    @PatchMapping("/{id}")
    @Operation(
            summary = "Da de baja o reactiva un dispositivo",
            description = "Idempotente. Dar de baja libera el vehículo del dispositivo.")
    @ApiResponse(responseCode = "200", description = "Dispositivo actualizado")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    public Mono<GpsDeviceResponse> cambiarActividad(
            @PathVariable UUID id, @Valid @RequestBody ActivoRequest request) {
        return service.cambiarActividad(id, request.active()).map(GpsDeviceResponse::desde);
    }

    @PutMapping("/{id}/vehicle")
    @Operation(summary = "Asigna el dispositivo a un vehículo")
    @ApiResponse(responseCode = "200", description = "Dispositivo asignado")
    @ApiResponse(responseCode = "404", description = "Dispositivo o vehículo no encontrado")
    @ApiResponse(
            responseCode = "409",
            description =
                    "Dispositivo de baja o en otro vehículo, o el vehículo ya tiene uno activo")
    @ApiResponse(responseCode = "422", description = "Vehículo retirado")
    public Mono<GpsDeviceResponse> asignar(
            @PathVariable UUID id, @Valid @RequestBody GpsDeviceVehicleRequest request) {
        return service.asignar(id, request.vehicleId()).map(GpsDeviceResponse::desde);
    }

    @PostMapping("/{id}/token")
    @Operation(
            summary = "Genera el token de ingesta del dispositivo",
            description =
                    "Devuelve el token una sola vez; solo se guarda su hash. Generar otro invalida"
                            + " el anterior. El dispositivo lo manda a /ingesta/osmand.")
    @ApiResponse(responseCode = "200", description = "Token generado: {token}")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    @ApiResponse(responseCode = "409", description = "Dispositivo de baja")
    public Mono<TokenDeDispositivoResponse> generarToken(@PathVariable UUID id) {
        return service.generarToken(id).map(TokenDeDispositivoResponse::new);
    }

    @DeleteMapping("/{id}/vehicle")
    @Operation(summary = "Libera el dispositivo de su vehículo", description = "Idempotente.")
    @ApiResponse(responseCode = "200", description = "Dispositivo libre")
    @ApiResponse(responseCode = "404", description = "Dispositivo no encontrado")
    public Mono<GpsDeviceResponse> liberar(@PathVariable UUID id) {
        return service.liberar(id).map(GpsDeviceResponse::desde);
    }
}
