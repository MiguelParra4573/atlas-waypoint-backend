package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.RevisionDePaquetes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/workdays")
public class WorkdayController {

    private final RevisionDePaquetes revision;

    public WorkdayController(RevisionDePaquetes revision) {
        this.revision = revision;
    }

    @PostMapping("/preview")
    @Operation(
            summary = "Revisa una lista de paquetes sin guardar nada",
            description =
                    "Cada fila sale correcta (OK), con sus errores (ERROR) o con la dirección por"
                            + " ubicar (UNRESOLVED), y el peso por vehículo y día.")
    @ApiResponse(responseCode = "200", description = "Resultado de cada fila")
    @ApiResponse(responseCode = "413", description = "La lista pesa demasiado")
    @ApiResponse(responseCode = "422", description = "Sin centro, sin filas o con más de 500")
    public Mono<WorkdayPreviewResponse> revisar(@Valid @RequestBody WorkdayPreviewRequest request) {
        return revision.revisar(request.centerId(), request.filas())
                .map(WorkdayPreviewResponse::desde);
    }
}
