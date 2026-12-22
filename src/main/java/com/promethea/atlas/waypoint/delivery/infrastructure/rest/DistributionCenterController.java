package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.DistributionCenterService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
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
@RequestMapping("/distribution-centers")
public class DistributionCenterController {

    private final DistributionCenterService centros;

    public DistributionCenterController(DistributionCenterService centros) {
        this.centros = centros;
    }

    @PostMapping
    @Operation(summary = "Crea un centro de distribución")
    @ApiResponse(responseCode = "201", description = "Centro creado")
    @ApiResponse(responseCode = "422", description = "Datos inválidos o nombre repetido")
    public Mono<ResponseEntity<DistributionCenterResponse>> crear(
            @Valid @RequestBody DistributionCenterRequest request) {
        return centros.crear(request.name(), request.lat(), request.lon(), request.address())
                .map(
                        centro ->
                                ResponseEntity.created(
                                                URI.create("/distribution-centers/" + centro.id()))
                                        .body(DistributionCenterResponse.desde(centro)));
    }

    @GetMapping
    @Operation(
            summary = "Lista los centros de distribución",
            description = "El filtro active acepta true (por defecto), false o all.")
    @ApiResponse(responseCode = "200", description = "Página de centros")
    @ApiResponse(responseCode = "422", description = "Filtro active inválido")
    public Mono<DistributionCenterPageResponse> listar(
            @RequestParam(defaultValue = "true") String active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.fromCallable(() -> FiltroActivo.desde(active))
                .flatMap(filtro -> centros.listar(filtro.orElse(null), new PageParams(page, size)))
                .map(DistributionCenterPageResponse::desde);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edita un centro de distribución")
    @ApiResponse(responseCode = "404", description = "El centro no existe")
    @ApiResponse(responseCode = "422", description = "Datos inválidos o nombre repetido")
    public Mono<DistributionCenterResponse> editar(
            @PathVariable UUID id, @Valid @RequestBody DistributionCenterRequest request) {
        return centros.editar(id, request.name(), request.lat(), request.lon(), request.address())
                .map(DistributionCenterResponse::desde);
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Da de baja o reactiva un centro de distribución")
    @ApiResponse(responseCode = "404", description = "El centro no existe")
    public Mono<DistributionCenterResponse> cambiarActivo(
            @PathVariable UUID id, @Valid @RequestBody ActivoRequest request) {
        return centros.cambiarActivo(id, Boolean.TRUE.equals(request.active()))
                .map(DistributionCenterResponse::desde);
    }
}
