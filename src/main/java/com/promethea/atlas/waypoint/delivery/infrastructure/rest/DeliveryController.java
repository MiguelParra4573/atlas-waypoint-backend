package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.FiltroInvalidoException;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.ParametrosDeFiltro;
import com.promethea.atlas.waypoint.delivery.application.CicloDeEntregaService;
import com.promethea.atlas.waypoint.delivery.application.DeliveryService;
import com.promethea.atlas.waypoint.delivery.application.FiltroDeEntregas;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
public class DeliveryController {

    private final DeliveryService deliveryService;
    private final CicloDeEntregaService cicloDeEntrega;

    public DeliveryController(
            DeliveryService deliveryService, CicloDeEntregaService cicloDeEntrega) {
        this.deliveryService = deliveryService;
        this.cicloDeEntrega = cicloDeEntrega;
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
                        new DeliveryService.NuevaEntrega(
                                request.originLocationId(),
                                request.originCenterId(),
                                request.destinationLocationId(),
                                request.plannedStart(),
                                request.plannedEnd(),
                                request.windowTemplateId(),
                                request.date(),
                                request.cargoKg()))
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

    @GetMapping("/deliveries")
    @Operation(
            summary = "Listar entregas",
            description =
                    "Lista paginada de entregas por inicio de la ventana, la más reciente primero"
                            + " (order=asc la invierte). Filtros opcionales y combinables: status"
                            + " (PENDING, IN_TRANSIT, DELAYED, DELIVERED o all), vehicleId,"
                            + " originLocationId, originCenterId, destinationLocationId, unassigned"
                            + " (true: sin vehículo; false: con vehículo), desde y hasta (instantes"
                            + " con zona; entran las ventanas que se solapan con [desde, hasta)) y"
                            + " q (trozo del nombre del origen o del destino, o de la placa).")
    @ApiResponse(responseCode = "200", description = "Lista de entregas obtenida exitosamente")
    @ApiResponse(responseCode = "422", description = "Algún filtro tiene un valor no válido")
    public Mono<DeliveryPageResponse> listar(
            @Nullable @RequestParam(required = false) String status,
            @Nullable @RequestParam(required = false) String vehicleId,
            @Nullable @RequestParam(required = false) String originLocationId,
            @Nullable @RequestParam(required = false) String originCenterId,
            @Nullable @RequestParam(required = false) String destinationLocationId,
            @Nullable @RequestParam(required = false) String unassigned,
            @Nullable @RequestParam(required = false) String desde,
            @Nullable @RequestParam(required = false) String hasta,
            @Nullable @RequestParam(required = false) String q,
            @Nullable @RequestParam(required = false) String order,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.fromCallable(
                        () -> {
                            OffsetDateTime inicio = ParametrosDeFiltro.instante("desde", desde);
                            OffsetDateTime fin = ParametrosDeFiltro.instante("hasta", hasta);
                            if (inicio != null && fin != null && inicio.isAfter(fin)) {
                                throw new FiltroInvalidoException(
                                        "hasta",
                                        "La fecha inicial no puede ser posterior a la final.",
                                        String.valueOf(hasta));
                            }
                            return new FiltroDeEntregas(
                                    ParametrosDeFiltro.opcion(
                                            DeliveryStatus.class, "status", status),
                                    ParametrosDeFiltro.uuid("vehicleId", vehicleId),
                                    ParametrosDeFiltro.uuid("originLocationId", originLocationId),
                                    ParametrosDeFiltro.uuid("originCenterId", originCenterId),
                                    ParametrosDeFiltro.uuid(
                                            "destinationLocationId", destinationLocationId),
                                    ParametrosDeFiltro.siNo("unassigned", unassigned),
                                    inicio,
                                    fin,
                                    ParametrosDeFiltro.texto("q", q),
                                    ParametrosDeFiltro.opcion(Orden.class, "order", order)
                                            == Orden.ASC);
                        })
                .flatMap(filtro -> deliveryService.listar(filtro, new PageParams(page, size)))
                .map(DeliveryPageResponse::desde);
    }

    private enum Orden {
        ASC,
        DESC
    }

    @GetMapping("/deliveries/assignable-vehicles")
    @Operation(
            summary = "Vehículos entre los que se asigna una entrega",
            description =
                    "Todos los operativos (sin retirados) por placa, hayan reportado posición o no."
                            + " acceptsDeliveries es falso en los que la asignación rechazaría por"
                            + " su estado.")
    @ApiResponse(responseCode = "200", description = "Lista obtenida exitosamente")
    @ApiResponse(responseCode = "403", description = "Sin permiso para gestionar entregas")
    public Flux<AssignableVehicleResponse> vehiculosAsignables() {
        return deliveryService.vehiculosElegibles().map(AssignableVehicleResponse::desde);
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

    @PostMapping("/deliveries/{id}/confirm")
    @Operation(
            summary = "Confirmar la entrega",
            description =
                    "El despachador confirma que el vehículo llegó: exige que esté dentro del"
                            + " radio del destino y la entrega IN_TRANSIT o DELAYED.")
    @ApiResponse(responseCode = "200", description = "Entrega confirmada como DELIVERED")
    @ApiResponse(responseCode = "403", description = "Sin permiso para confirmar entregas")
    @ApiResponse(responseCode = "404", description = "Entrega no encontrada")
    @ApiResponse(
            responseCode = "409",
            description = "Vehículo fuera del radio del destino o estado que no admite confirmar")
    public ResponseEntity<Mono<DeliveryResponse>> confirmar(@PathVariable UUID id) {
        return ResponseEntity.ok(cicloDeEntrega.confirmar(id).map(DeliveryResponse::desde));
    }
}
