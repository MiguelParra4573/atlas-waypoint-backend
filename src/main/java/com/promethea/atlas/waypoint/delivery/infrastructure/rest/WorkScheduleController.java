package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.WorkScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/work-schedules")
public class WorkScheduleController {

    private final WorkScheduleService horarios;

    public WorkScheduleController(WorkScheduleService horarios) {
        this.horarios = horarios;
    }

    @GetMapping
    @Operation(
            summary = "Lista los horarios de trabajo",
            description = "El general primero (centerId nulo) y luego las excepciones por centro.")
    @ApiResponse(responseCode = "200", description = "Horarios")
    public Mono<List<WorkScheduleResponse>> listar() {
        return horarios.listar().map(WorkScheduleResponse::desde).collectList();
    }

    @PutMapping("/default")
    @Operation(summary = "Guarda el horario general")
    @ApiResponse(responseCode = "422", description = "Datos inválidos")
    public Mono<WorkScheduleResponse> guardarGeneral(
            @Valid @RequestBody WorkScheduleRequest request) {
        return guardar(null, request);
    }

    @PutMapping("/centers/{centerId}")
    @Operation(summary = "Guarda el horario propio de un centro")
    @ApiResponse(responseCode = "404", description = "El centro no existe")
    @ApiResponse(responseCode = "422", description = "Datos inválidos")
    public Mono<WorkScheduleResponse> guardarDeCentro(
            @PathVariable UUID centerId, @Valid @RequestBody WorkScheduleRequest request) {
        return guardar(centerId, request);
    }

    @DeleteMapping("/centers/{centerId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Quita el horario propio de un centro: vuelve al general")
    @ApiResponse(responseCode = "204", description = "El centro usa el general")
    @ApiResponse(responseCode = "404", description = "El centro no existe")
    public Mono<Void> volverAlGeneral(@PathVariable UUID centerId) {
        return horarios.volverAlGeneral(centerId);
    }

    private Mono<WorkScheduleResponse> guardar(
            @Nullable UUID centerId, WorkScheduleRequest request) {
        return request.aHorario(centerId)
                .flatMap(horarios::guardar)
                .map(WorkScheduleResponse::desde);
    }
}
