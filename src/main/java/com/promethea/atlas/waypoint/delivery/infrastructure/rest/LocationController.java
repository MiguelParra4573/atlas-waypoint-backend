package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.LocationService;
import com.promethea.atlas.waypoint.delivery.domain.InvalidLocationFilterException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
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
    @Operation(
            summary = "Lista los puntos de entrega",
            description = "El filtro active acepta true (por defecto), false o all.")
    @ApiResponse(responseCode = "200", description = "Lista paginada de puntos de entrega")
    @ApiResponse(responseCode = "422", description = "Filtro active inválido")
    public Mono<LocationPageResponse> listar(
            @RequestParam(defaultValue = "true") String active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Mono.fromCallable(() -> aFiltro(active))
                .flatMap(
                        filtro ->
                                locationService.listar(
                                        filtro.orElse(null), new PageParams(page, size)))
                .map(LocationPageResponse::desde);
    }

    private static Optional<Boolean> aFiltro(String active) {
        return switch (active.toLowerCase(Locale.ROOT)) {
            case "true" -> Optional.of(true);
            case "false" -> Optional.of(false);
            case "all" -> Optional.empty();
            default -> throw new InvalidLocationFilterException(active);
        };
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
