package com.promethea.atlas.waypoint.place.infrastructure.rest;

import com.promethea.atlas.waypoint.common.ratelimit.LimitadorDeTasa;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitProperties;
import com.promethea.atlas.waypoint.place.application.PlaceSearch;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
public class PlaceController {

    private final PlaceSearch buscador;
    private final LimitadorDeTasa limitador;
    private final RateLimitProperties limites;

    public PlaceController(
            PlaceSearch buscador, LimitadorDeTasa limitador, RateLimitProperties limites) {
        this.buscador = buscador;
        this.limitador = limitador;
        this.limites = limites;
    }

    @GetMapping("/places")
    @Operation(
            summary = "Busca lugares para ubicar el mapa",
            description =
                    "Barrios, calles, cruces, sitios y direcciones de Quito. Las palabras van en"
                            + " cualquier orden, sin importar tildes ni mayúsculas. Datos ©"
                            + " colaboradores de OpenStreetMap, ODbL 1.0.")
    @ApiResponse(responseCode = "200", description = "Los mejores resultados, quizá ninguno")
    @ApiResponse(responseCode = "422", description = "Búsqueda demasiado corta o demasiado larga")
    @ApiResponse(responseCode = "429", description = "Demasiadas búsquedas seguidas")
    public Mono<PlaceListResponse> buscar(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "10") int limit,
            @AuthenticationPrincipal Jwt jwt) {
        return limitador
                .exigir("places:" + jwt.getSubject(), limites.lugaresPorUsuario())
                .then(Mono.defer(() -> buscador.buscar(q, limit)))
                .map(PlaceListResponse::desde);
    }
}
