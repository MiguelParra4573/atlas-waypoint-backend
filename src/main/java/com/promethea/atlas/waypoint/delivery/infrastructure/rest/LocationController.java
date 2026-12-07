package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.LocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/locations")
public class LocationController {

    private final LocationService locationService;

    public LocationController(LocationService locationService) {
        this.locationService = locationService;
    }

    @PostMapping
    @Operation(summary = "Crea un punto de entrega")
    @ApiResponse(responseCode = "201", description = "Punto de entrega creado")
    public Mono<ResponseEntity<LocationResponse>> crear(
            @Valid @RequestBody LocationRequest request) {
        return locationService
                .crear(request.name(), request.lat(), request.lon(), request.radiusM())
                .map(
                        punto ->
                                ResponseEntity.created(URI.create("/locations/" + punto.id()))
                                        .body(LocationResponse.desde(punto)));
    }

    @GetMapping
    @Operation(summary = "Lista los puntos de entrega activos")
    @ApiResponse(responseCode = "200", description = "Lista de puntos de entrega activos")
    public Mono<LocationPageResponse> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return locationService.listar(new PageParams(page, size)).map(LocationPageResponse::desde);
    }

    @PostMapping("/{id}/deactivate")
    public Mono<LocationResponse> desactivar(@PathVariable UUID id) {
        return locationService.desactivar(id).map(LocationResponse::desde);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borra un punto de entrega")
    @ApiResponse(responseCode = "204", description = "Punto de entrega borrado")
    public Mono<ResponseEntity<Void>> borrar(@PathVariable UUID id) {
        return locationService.borrar(id).then(Mono.just(ResponseEntity.noContent().build()));
    }
}
