package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.DeliveryWindowTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalTime;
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

@RestController
@RequestMapping("/delivery-window-templates")
public class DeliveryWindowTemplateController {

    private final DeliveryWindowTemplateService plantillas;

    public DeliveryWindowTemplateController(DeliveryWindowTemplateService plantillas) {
        this.plantillas = plantillas;
    }

    @PostMapping
    @Operation(summary = "Crea una plantilla de ventana horaria")
    @ApiResponse(responseCode = "201", description = "Plantilla creada")
    @ApiResponse(
            responseCode = "422",
            description = "Datos inválidos, fin <= inicio o nombre repetido")
    public Mono<ResponseEntity<DeliveryWindowTemplateResponse>> crear(
            @Valid @RequestBody DeliveryWindowTemplateRequest request) {
        return plantillas
                .crear(
                        request.name(),
                        LocalTime.parse(request.startTime()),
                        LocalTime.parse(request.endTime()))
                .map(
                        plantilla ->
                                ResponseEntity.created(
                                                URI.create(
                                                        "/delivery-window-templates/"
                                                                + plantilla.id()))
                                        .body(DeliveryWindowTemplateResponse.desde(plantilla)));
    }

    @GetMapping
    @Operation(
            summary = "Lista las plantillas de ventana",
            description = "El filtro active acepta true (por defecto), false o all.")
    @ApiResponse(responseCode = "200", description = "Página de plantillas")
    @ApiResponse(responseCode = "422", description = "Filtro active inválido")
    public Mono<DeliveryWindowTemplatePageResponse> listar(
            @RequestParam(defaultValue = "true") String active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.fromCallable(() -> FiltroActivo.desde(active))
                .flatMap(
                        filtro ->
                                plantillas.listar(filtro.orElse(null), new PageParams(page, size)))
                .map(DeliveryWindowTemplatePageResponse::desde);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita una plantilla de ventana")
    @ApiResponse(responseCode = "404", description = "La plantilla no existe")
    @ApiResponse(
            responseCode = "422",
            description = "Datos inválidos, fin <= inicio o nombre repetido")
    public Mono<DeliveryWindowTemplateResponse> editar(
            @PathVariable UUID id, @Valid @RequestBody DeliveryWindowTemplateRequest request) {
        return plantillas
                .editar(
                        id,
                        request.name(),
                        LocalTime.parse(request.startTime()),
                        LocalTime.parse(request.endTime()))
                .map(DeliveryWindowTemplateResponse::desde);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Da de baja o reactiva una plantilla de ventana")
    @ApiResponse(responseCode = "404", description = "La plantilla no existe")
    public Mono<DeliveryWindowTemplateResponse> cambiarActivo(
            @PathVariable UUID id, @Valid @RequestBody ActivoRequest request) {
        return plantillas
                .cambiarActivo(id, Boolean.TRUE.equals(request.active()))
                .map(DeliveryWindowTemplateResponse::desde);
    }
}
