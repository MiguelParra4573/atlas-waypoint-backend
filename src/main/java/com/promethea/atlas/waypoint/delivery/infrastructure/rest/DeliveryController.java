package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.DeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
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
public class DeliveryController {

    private final DeliveryService deliveryService;

    public DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @PostMapping("/deliveries")
    @Operation(
            summary = "Crear una nueva entrega",
            description = "Crea una nueva entrega con los datos proporcionados.")
    @ApiResponse(responseCode = "201", description = "Entrega creada exitosamente")
    @ApiResponse(responseCode = "422", description = "Datos, ventana o puntos de entrega inválidos")
    public Mono<ResponseEntity<DeliveryResponse>> crear(
            @Valid @RequestBody DeliveryRequest request) {
        return deliveryService
                .crear(
                        request.originLocationId(),
                        request.destinationLocationId(),
                        request.plannedStart(),
                        request.plannedEnd(),
                        request.cargoKg())
                .map(
                        entrega ->
                                ResponseEntity.created(
                                                java.net.URI.create("/deliveries/" + entrega.id()))
                                        .body(DeliveryResponse.desde(entrega)));
    }

    @PutMapping("/deliveries/{id}/vehicle")
    @Operation(
            summary = "Asignar un vehículo a una entrega",
            description = "Asigna un vehículo a una entrega existente.")
    @ApiResponse(responseCode = "200", description = "Vehículo asignado exitosamente")
    @ApiResponse(responseCode = "404", description = "Entrega no encontrada")
    @ApiResponse(responseCode = "409", description = "Conflicto al asignar el vehículo")
    public ResponseEntity<Mono<DeliveryResponse>> asignar(
            @PathVariable UUID id, @Valid @RequestBody VehicleAssignmentRequest request) {
        return ResponseEntity.ok(
                deliveryService.asignar(id, request.vehicleId()).map(DeliveryResponse::desde));
    }

    @GetMapping("/deliveries/pending")
    @Operation(
            summary = "Obtener entregas pendientes",
            description = "Obtiene una lista paginada de entregas pendientes.")
    @ApiResponse(
            responseCode = "200",
            description = "Lista de entregas pendientes obtenida exitosamente")
    public ResponseEntity<Mono<DeliveryPageResponse>> pendientes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(
                deliveryService
                        .pendientes(new PageParams(page, size))
                        .map(DeliveryPageResponse::desde));
    }

    @GetMapping("/vehicles/{vehicleId}/deliveries")
    @Operation(
            summary = "Obtener entregas de un vehículo",
            description = "Obtiene una lista de entregas asociadas a un vehículo específico.")
    @ApiResponse(
            responseCode = "200",
            description = "Lista de entregas del vehículo obtenida exitosamente")
    public ResponseEntity<Mono<VehicleDeliveriesResponse>> delVehiculo(
            @PathVariable UUID vehicleId) {
        return ResponseEntity.ok(
                deliveryService.delVehiculo(vehicleId).map(VehicleDeliveriesResponse::desde));
    }

    /*
    ESQUELETO · confirmar   (P13, etapa 4)
    Firma     @PostMapping("/deliveries/{id}/confirm")
              public ResponseEntity<Mono<DeliveryResponse>> confirmar(@PathVariable UUID id)
    Campos    Agrega CicloDeEntregaService cicloDeEntrega al constructor, `private final`.
    Hace      cicloDeEntrega.confirmar(id) convertido con DeliveryResponse.desde, igual que
              asignar.
    Ojo       @Operation y un @ApiResponse por código: 200, 403, 404 y 409 (fuera del radio o
              estado que no admite confirmar).
    Igual a   asignar, en esta misma clase.
    Terminaste DeliveryControllerTests.confirmarDentroDelRadioDevuelve200 pasa. Al terminar,
              borra este comentario.
    */
}
